import { useCallback, useEffect, useSyncExternalStore } from "react";
import * as bookmarksApi from "@/api/bookmarks";
import type { BookmarkFolder, BookmarkResponse, SavedArticleResponse } from "@/api/bookmarks/types";
import type { ArticleListItem } from "@/api/articles/types";
import { authSession } from "@/features/auth/utils/authSession";
import { AUTH_CHANGE } from "@/shared/constants/events";
import { normalizeError } from "@/shared/lib/normalizeError";
import type { UserId } from "@/types/ids";

export const ARTICLE_DRAG_TYPE = "application/x-monew-article";

// 기존 NewsCard와 상세 모달은 문자열 필드를 사용한다.
type SavedArticle = Omit<SavedArticleResponse, "sourceUrl" | "summary"> & ArticleListItem;

type BookmarkSnapshot = {
  articles: SavedArticle[];
  folders: BookmarkFolder[];
  hasLoaded: boolean;
  isLoading: boolean;
  isMutating: boolean;
  error: string | null;
};

type UserStore = {
  userId: NonNullable<UserId>;
  snapshot: BookmarkSnapshot;
  disposed: boolean;
  version: number;
  controllers: Set<AbortController>;
  loadPromise: Promise<boolean> | null;
};

const EMPTY_SNAPSHOT: BookmarkSnapshot = {
  articles: [],
  folders: [],
  hasLoaded: false,
  isLoading: false,
  isMutating: false,
  error: null,
};

const stores = new Map<string, UserStore>();
const listeners = new Set<() => void>();
let sessionUserId = authSession.read()?.id ?? null;

function emitChange() {
  listeners.forEach((listener) => listener());
}

function resetSession() {
  const nextUserId = authSession.read()?.id ?? null;
  // 동일 사용자의 토큰 갱신은 진행 중인 요청과 데이터를 유지한다.
  if (sessionUserId === nextUserId) return;
  sessionUserId = nextUserId;
  stores.forEach((store) => {
    store.disposed = true;
    store.version += 1;
    store.controllers.forEach((controller) => controller.abort());
  });
  stores.clear();
  emitChange();
}

window.addEventListener(AUTH_CHANGE, resetSession);
if (import.meta.hot) {
  import.meta.hot.dispose(() => {
    window.removeEventListener(AUTH_CHANGE, resetSession);
    stores.forEach((store) => {
      store.disposed = true;
      store.controllers.forEach((controller) => controller.abort());
    });
  });
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => { listeners.delete(listener); };
}

function isCurrent(store: UserStore) {
  return !store.disposed && stores.get(store.userId) === store
    && authSession.read()?.id === store.userId;
}

function getStore(userId: UserId): UserStore | null {
  if (!userId || authSession.read()?.id !== userId) return null;
  let store = stores.get(userId);
  if (!store) {
    store = {
      userId,
      snapshot: EMPTY_SNAPSHOT,
      disposed: false,
      version: 0,
      controllers: new Set(),
      loadPromise: null,
    };
    stores.set(userId, store);
  }
  return store;
}

function publish(store: UserStore, changes: Partial<BookmarkSnapshot>) {
  if (!isCurrent(store)) return;
  store.snapshot = { ...store.snapshot, ...changes };
  emitChange();
}

function responseData(data: BookmarkResponse) {
  return {
    articles: data.articles.map((article) => ({
      ...article,
      sourceUrl: article.sourceUrl ?? "",
      summary: article.summary ?? "",
    })),
    folders: data.folders,
  };
}

function reloadStore(store: UserStore): Promise<boolean> {
  if (!isCurrent(store) || store.snapshot.isMutating) return Promise.resolve(false);
  if (store.loadPromise) return store.loadPromise;

  const version = ++store.version;
  const controller = new AbortController();
  store.controllers.add(controller);
  publish(store, { isLoading: true, error: null });

  const request = (async () => {
    try {
      const data = await bookmarksApi.getBookmarks(controller.signal);
      if (!isCurrent(store) || version !== store.version) return false;
      publish(store, { ...responseData(data), hasLoaded: true });
      return true;
    } catch (error) {
      if (isCurrent(store) && !controller.signal.aborted && version === store.version) {
        publish(store, { error: normalizeError(error).message });
      }
      return false;
    } finally {
      store.controllers.delete(controller);
      if (isCurrent(store) && version === store.version) {
        store.loadPromise = null;
        publish(store, { isLoading: false });
      }
    }
  })();
  store.loadPromise = request;
  return request;
}

// 사용자별로 쓰기와 후속 조회를 묶어 중복 조작과 응답 순서 역전을 막는다.
async function mutateStore<T>(
  store: UserStore | null,
  mutation: (signal: AbortSignal) => Promise<T>,
): Promise<{ value: T } | null> {
  if (!store || !isCurrent(store) || !store.snapshot.hasLoaded
    || store.snapshot.isLoading || store.snapshot.isMutating) return null;

  const version = ++store.version;
  const controller = new AbortController();
  store.controllers.add(controller);
  publish(store, { isMutating: true, error: null });
  let committed = false;

  try {
    const value = await mutation(controller.signal);
    committed = true;
    if (!isCurrent(store) || version !== store.version) return null;

    // 204 응답에는 메모 날짜가 없어 서버 목록을 다시 받아 정확한 값을 공유한다.
    const data = await bookmarksApi.getBookmarks(controller.signal);
    if (!isCurrent(store) || version !== store.version) return null;
    publish(store, { ...responseData(data), hasLoaded: true });
    return { value };
  } catch (error) {
    if (isCurrent(store) && !controller.signal.aborted && version === store.version) {
      publish(store, {
        hasLoaded: committed ? false : store.snapshot.hasLoaded,
        error: committed
          ? "변경은 저장되었지만 목록을 불러오지 못했습니다. 다시 불러와 주세요."
          : normalizeError(error).message,
      });
    }
    return null;
  } finally {
    store.controllers.delete(controller);
    if (isCurrent(store) && version === store.version) {
      publish(store, { isMutating: false });
    }
  }
}

function validateFolderName(store: UserStore, name: string, folderId?: string) {
  if (!name || name.length > 30) throw new Error("폴더 이름은 1~30자로 입력해 주세요.");
  if (name === "전체 기사") throw new Error("전체 기사는 폴더 이름으로 사용할 수 없습니다.");
  if (store.snapshot.folders.some((folder) => folder.name === name && folder.id !== folderId)) {
    throw new Error("이미 존재하는 폴더 이름입니다.");
  }
}

function requireSavedArticle(store: UserStore, articleId: string) {
  const article = store.snapshot.articles.find((saved) => saved.id === articleId);
  if (!article) throw new Error("저장한 기사를 찾을 수 없습니다.");
  return article;
}

export default function useSavedArticles(userId: UserId) {
  const store = getStore(userId);
  const getSnapshot = useCallback(
    () => store && isCurrent(store) ? store.snapshot : EMPTY_SNAPSHOT,
    [store],
  );
  const snapshot = useSyncExternalStore(subscribe, getSnapshot, () => EMPTY_SNAPSHOT);

  useEffect(() => {
    if (store && !store.snapshot.hasLoaded && !store.snapshot.error) {
      void reloadStore(store);
    }
  }, [store]);

  const toggleSavedArticle = async (article: ArticleListItem) => {
    const result = await mutateStore(store, async (signal) => {
      if (store!.snapshot.articles.some((saved) => saved.id === article.id)) {
        await bookmarksApi.unsaveArticle(article.id, signal);
      } else {
        await bookmarksApi.saveArticle(article.id, signal);
      }
    });
    return result !== null;
  };

  const addFolder = async (folderName: string) => {
    const result = await mutateStore(store, async (signal) => {
      const name = folderName.trim();
      validateFolderName(store!, name);
      return bookmarksApi.createBookmarkFolder({ name }, signal);
    });
    return result?.value.id ?? null;
  };

  const renameFolder = async (folderId: string, folderName: string) => {
    const result = await mutateStore(store, async (signal) => {
      if (!store!.snapshot.folders.some((folder) => folder.id === folderId)) {
        throw new Error("폴더를 찾을 수 없습니다.");
      }
      const name = folderName.trim();
      validateFolderName(store!, name, folderId);
      await bookmarksApi.renameBookmarkFolder(folderId, { name }, signal);
    });
    return result !== null;
  };

  const deleteFolder = async (folderId: string) => {
    const result = await mutateStore(store, async (signal) => {
      if (!store!.snapshot.folders.some((folder) => folder.id === folderId)) {
        throw new Error("폴더를 찾을 수 없습니다.");
      }
      await bookmarksApi.deleteBookmarkFolder(folderId, signal);
    });
    return result !== null;
  };

  const moveSavedArticle = async (articleId: string, folderId: string | null) => {
    const result = await mutateStore(store, async (signal) => {
      requireSavedArticle(store!, articleId);
      if (folderId !== null && !store!.snapshot.folders.some((folder) => folder.id === folderId)) {
        throw new Error("폴더를 찾을 수 없습니다.");
      }
      await bookmarksApi.moveSavedArticle(articleId, { folderId }, signal);
    });
    return result !== null;
  };

  const updateArticleMemo = async (articleId: string, memo: string) => {
    const result = await mutateStore(store, async (signal) => {
      requireSavedArticle(store!, articleId);
      if (memo.length > 1000) throw new Error("메모는 1000자까지 입력할 수 있습니다.");
      await bookmarksApi.saveArticleMemo(articleId, { memo: memo.trim() }, signal);
    });
    return result !== null;
  };

  const deleteArticleMemo = async (articleId: string) => {
    const result = await mutateStore(store, async (signal) => {
      requireSavedArticle(store!, articleId);
      await bookmarksApi.deleteArticleMemo(articleId, signal);
    });
    return result !== null;
  };

  return {
    savedArticles: snapshot.articles,
    folders: snapshot.folders,
    isArticleSaved: (articleId: string) => snapshot.articles.some((article) => article.id === articleId),
    toggleSavedArticle,
    addFolder,
    renameFolder,
    deleteFolder,
    moveSavedArticle,
    getArticleMemo: (articleId: string) => snapshot.articles.find((article) => article.id === articleId)?.memo ?? "",
    updateArticleMemo,
    deleteArticleMemo,
    memoArticles: snapshot.articles.filter((article) => Boolean(article.memo?.trim())),
    isLoading: snapshot.isLoading || Boolean(store && !snapshot.hasLoaded && !snapshot.error && !snapshot.isMutating),
    isPending: !store || !snapshot.hasLoaded || snapshot.isLoading || snapshot.isMutating,
    error: snapshot.error,
    reload: async () => store ? await reloadStore(store) : false,
  };
}
