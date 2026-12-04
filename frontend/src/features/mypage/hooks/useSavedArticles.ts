import { useSyncExternalStore } from "react";
import type { ArticleListItem } from "@/api/articles/types";
import type { UserId } from "@/types/ids";

const CHANGE_EVENT = "saved-articles-changed";

export const ARTICLE_DRAG_TYPE = "application/x-monew-article";

type SavedArticle = ArticleListItem & {
  folderId: string | null;
  memo?: string;
  memoCreatedAt?: string | null; // [추가] 메모 작성일
  memoUpdatedAt?: string | null; // [추가] 메모 수정일
};

type BookmarkFolder = {
  id: string;
  name: string;
};

type BookmarkStore = {
  articles: SavedArticle[];
  folders: BookmarkFolder[];
};

function subscribe(callback: () => void) {
  window.addEventListener(CHANGE_EVENT, callback);
  window.addEventListener("storage", callback);

  return () => {
    window.removeEventListener(CHANGE_EVENT, callback);
    window.removeEventListener("storage", callback);
  };
}

function parseStore(value: string): BookmarkStore {
  try {
    const data = JSON.parse(value);

    // 기존에 저장했던 기사 데이터 유지
    if (Array.isArray(data)) {
      return {
        articles: data.map((article) => ({
          ...article,
          folderId: null,
        })),
        folders: [],
      };
    }

    return {
      articles: Array.isArray(data?.articles) ? data.articles : [],
      folders: Array.isArray(data?.folders) ? data.folders : [],
    };
  } catch {
    return { articles: [], folders: [] };
  }
}

export default function useSavedArticles(userId: UserId) {
  const storageKey = `monew-saved-articles-${userId}`;

  const getSnapshot = () => {
    if (!userId) return "[]";

    try {
      return localStorage.getItem(storageKey) ?? "[]";
    } catch {
      return "[]";
    }
  };

  const snapshot = useSyncExternalStore(subscribe, getSnapshot);
  const store = parseStore(snapshot);

  const savedArticles = store.articles;
  const folders = store.folders;

  // 변경된 데이터 저장
  const saveStore = (updated: BookmarkStore) => {
    if (!userId) return false;

    try {
      localStorage.setItem(storageKey, JSON.stringify(updated));
      window.dispatchEvent(new Event(CHANGE_EVENT));
      return true;
    } catch {
      alert("저장 중 오류가 발생했습니다.");
      return false;
    }
  };

  // 기사 저장 여부 확인
  const isArticleSaved = (articleId: string) => {
    return savedArticles.some(
        (article) => article.id === articleId,
    );
  };

  // 기사 저장 및 저장 취소
  const toggleSavedArticle = (article: ArticleListItem) => {
    const current = parseStore(getSnapshot());

    const exists = current.articles.some(
        (saved) => saved.id === article.id,
    );

    const articles = exists
        ? current.articles.filter(
            (saved) => saved.id !== article.id,
        )
        : [
          {
            ...article,
            folderId: null,
            memo: "",
            memoCreatedAt: null,
            memoUpdatedAt: null,
          },
          ...current.articles,
        ];

    saveStore({ ...current, articles });
  };

  // 폴더 추가
  const addFolder = (folderName: string) => {
    const name = folderName.trim();
    const current = parseStore(getSnapshot());

    if (!name) return null;

    if (
        name === "전체 기사" ||
        current.folders.some((folder) => folder.name === name)
    ) {
      alert("이미 존재하는 폴더 이름입니다.");
      return null;
    }

    const newFolder = {
      id:
          globalThis.crypto?.randomUUID?.() ??
          `${Date.now()}-${Math.random()}`,
      name,
    };

    const success = saveStore({
      ...current,
      folders: [...current.folders, newFolder],
    });

    return success ? newFolder.id : null;
  };

  // 폴더 이름 수정
  const renameFolder = (
      folderId: string,
      folderName: string,
  ) => {
    const name = folderName.trim();
    const current = parseStore(getSnapshot());

    if (!name || folderId === "all") return false;

    if (
        name === "전체 기사" ||
        current.folders.some(
            (folder) =>
                folder.name === name && folder.id !== folderId,
        )
    ) {
      alert("이미 존재하는 폴더 이름입니다.");
      return false;
    }

    return saveStore({
      ...current,
      folders: current.folders.map((folder) =>
          folder.id === folderId
              ? { ...folder, name }
              : folder,
      ),
    });
  };

  // 폴더 삭제 및 기사 분류 해제
  const deleteFolder = (folderId: string) => {
    if (folderId === "all") return false;

    const current = parseStore(getSnapshot());

    return saveStore({
      folders: current.folders.filter(
          (folder) => folder.id !== folderId,
      ),
      articles: current.articles.map((article) =>
          article.folderId === folderId
              ? { ...article, folderId: null }
              : article,
      ),
    });
  };

  // 기사 폴더 이동
  const moveSavedArticle = (
      articleId: string,
      folderId: string | null,
  ) => {
    const current = parseStore(getSnapshot());

    if (
        !current.articles.some(
            (article) => article.id === articleId,
        )
    ) {
      return false;
    }

    if (
        folderId !== null &&
        !current.folders.some(
            (folder) => folder.id === folderId,
        )
    ) {
      return false;
    }

    return saveStore({
      ...current,
      articles: current.articles.map((article) =>
          article.id === articleId
              ? { ...article, folderId }
              : article,
      ),
    });
  };

  // 기사 메모 조회
  const getArticleMemo = (articleId: string) => {
    return (
        savedArticles.find(
            (article) => article.id === articleId,
        )?.memo ?? ""
    );
  };

  // [추가] 메모가 작성된 기사만 조회
  const memoArticles = savedArticles.filter(
      (article) => Boolean(article.memo?.trim()),
  );

  // [수정] 기사 메모 저장 및 수정
  const updateArticleMemo = (
      articleId: string,
      memo: string,
  ) => {
    const current = parseStore(getSnapshot());
    const content = memo.trim();
    const now = new Date().toISOString();

    if (
        !current.articles.some(
            (article) => article.id === articleId,
        )
    ) {
      return false;
    }

    if (content.length > 1000) return false;

    return saveStore({
      ...current,
      articles: current.articles.map((article) => {
        if (article.id !== articleId) {
          return article;
        }

        // 메모 삭제 시 날짜도 초기화
        if (!content) {
          return {
            ...article,
            memo: "",
            memoCreatedAt: null,
            memoUpdatedAt: null,
          };
        }

        // 최초 작성일은 유지하고 수정일만 갱신
        return {
          ...article,
          memo: content,
          memoCreatedAt: article.memo?.trim()
              ? article.memoCreatedAt ?? null
              : now,
          memoUpdatedAt: now,
        };
      }),
    });
  };

  // 기사 메모 삭제
  const deleteArticleMemo = (articleId: string) => {
    return updateArticleMemo(articleId, "");
  };

  return {
    savedArticles,
    folders,
    isArticleSaved,
    toggleSavedArticle,
    addFolder,
    renameFolder,
    deleteFolder,
    moveSavedArticle,
    getArticleMemo,
    updateArticleMemo,
    deleteArticleMemo,
    memoArticles, // [추가]
  };
}