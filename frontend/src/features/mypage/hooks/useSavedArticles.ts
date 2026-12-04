import { useSyncExternalStore } from "react";
import type { ArticleListItem } from "@/api/articles/types";
import type { UserId } from "@/types/ids";

const CHANGE_EVENT = "saved-articles-changed";

function subscribe(callback: () => void) {
  window.addEventListener(CHANGE_EVENT, callback);
  window.addEventListener("storage", callback);

  return () => {
    window.removeEventListener(CHANGE_EVENT, callback);
    window.removeEventListener("storage", callback);
  };
}

export default function useSavedArticles(userId: UserId) {
  const storageKey = `monew-saved-articles-${userId}`;

  // 저장한 기사 조회
  const getSnapshot = () => {
    if (!userId) return "[]";

    try {
      return localStorage.getItem(storageKey) ?? "[]";
    } catch {
      return "[]";
    }
  };

  const snapshot = useSyncExternalStore(subscribe, getSnapshot);

  // 저장된 문자열을 기사 객체로 변환
  const parseArticles = (value: string): ArticleListItem[] => {
    try {
      const data = JSON.parse(value);
      return Array.isArray(data) ? data : [];
    } catch {
      return [];
    }
  };

  const savedArticles = parseArticles(snapshot);

  // 기사 저장 여부 확인
  const isArticleSaved = (articleId: string) => {
    return savedArticles.some(
        (article) => article.id === articleId
    );
  };

  // 기사 저장 및 저장 취소
  const toggleSavedArticle = (article: ArticleListItem) => {
    if (!userId) return;

    const current = parseArticles(getSnapshot());

    const exists = current.some(
        (saved) => saved.id === article.id
    );

    const updated = exists
        ? current.filter((saved) => saved.id !== article.id)
        : [article, ...current];

    localStorage.setItem(
        storageKey,
        JSON.stringify(updated)
    );

    window.dispatchEvent(new Event(CHANGE_EVENT));
  };

  return {
    savedArticles,
    isArticleSaved,
    toggleSavedArticle,
  };
}