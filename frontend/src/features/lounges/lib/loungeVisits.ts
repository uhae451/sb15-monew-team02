/* 내 라운지의 '새 글' 빨간 점: 라운지를 마지막으로 연 시각을 브라우저에 저장하고 마지막 글 시각과 비교한다. */
import type { UserId } from "@/types/ids";

const key = (userId: UserId) => `monew.lounge.visits.${userId ?? "guest"}`;

const read = (userId: UserId): Record<string, string> => {
  try {
    return JSON.parse(localStorage.getItem(key(userId)) ?? "{}") as Record<string, string>;
  } catch {
    return {};
  }
};

export const loungeVisits = {
  markVisited(userId: UserId, loungeId: string) {
    const visits = read(userId);
    visits[loungeId] = new Date().toISOString();
    localStorage.setItem(key(userId), JSON.stringify(visits));
  },
  hasNewPost(userId: UserId, loungeId: string, lastPostAt: string | null) {
    if (!lastPostAt) return false;
    const visitedAt = read(userId)[loungeId];
    return !visitedAt || new Date(lastPostAt) > new Date(visitedAt);
  },
};
