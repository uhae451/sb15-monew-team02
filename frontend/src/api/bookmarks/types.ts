import type { ArticleListItem } from "@/api/articles/types";

export type SavedArticleResponse = Omit<ArticleListItem, "sourceUrl" | "summary"> & {
  sourceUrl: string | null;
  summary: string | null;
  folderId: string | null;
  memo: string | null;
  createdAt: string;
  memoCreatedAt: string | null;
  memoUpdatedAt: string | null;
  available: boolean;
};

export type BookmarkFolder = {
  id: string;
  name: string;
  articleCount: number;
  createdAt: string;
  updatedAt: string;
};

export type BookmarkResponse = {
  articles: SavedArticleResponse[];
  folders: BookmarkFolder[];
};

export type BookmarkFolderBody = { name: string };
export type MoveSavedArticleBody = { folderId: string | null };
export type SaveArticleMemoBody = { memo: string };
