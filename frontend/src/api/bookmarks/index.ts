import { http } from "@/shared/lib/http";
import type * as T from "@/api/bookmarks/types";

export async function getBookmarks(signal?: AbortSignal): Promise<T.BookmarkResponse> {
  const { data } = await http.get<T.BookmarkResponse>("/bookmarks", { signal });
  return data;
}

export async function saveArticle(articleId: string, signal?: AbortSignal): Promise<void> {
  await http.put<void>(`/bookmarks/articles/${articleId}`, undefined, { signal });
}

export async function unsaveArticle(articleId: string, signal?: AbortSignal): Promise<void> {
  await http.delete<void>(`/bookmarks/articles/${articleId}`, { signal });
}

export async function createBookmarkFolder(
  body: T.BookmarkFolderBody,
  signal?: AbortSignal,
): Promise<T.BookmarkFolder> {
  const { data } = await http.post<T.BookmarkFolder>("/bookmarks/folders", body, { signal });
  return data;
}

export async function renameBookmarkFolder(
  folderId: string,
  body: T.BookmarkFolderBody,
  signal?: AbortSignal,
): Promise<void> {
  await http.patch<void>(`/bookmarks/folders/${folderId}`, body, { signal });
}

export async function deleteBookmarkFolder(folderId: string, signal?: AbortSignal): Promise<void> {
  await http.delete<void>(`/bookmarks/folders/${folderId}`, { signal });
}

export async function moveSavedArticle(
  articleId: string,
  body: T.MoveSavedArticleBody,
  signal?: AbortSignal,
): Promise<void> {
  await http.patch<void>(`/bookmarks/articles/${articleId}/folder`, body, { signal });
}

export async function saveArticleMemo(
  articleId: string,
  body: T.SaveArticleMemoBody,
  signal?: AbortSignal,
): Promise<void> {
  await http.put<void>(`/bookmarks/articles/${articleId}/memo`, body, { signal });
}

export async function deleteArticleMemo(articleId: string, signal?: AbortSignal): Promise<void> {
  await http.delete<void>(`/bookmarks/articles/${articleId}/memo`, { signal });
}
