import { useCallback } from "react";
import { useNavigate } from "react-router";
import { toast } from "react-toastify";
import { getArticle } from "@/api/articles";
import type { NotificationsItem } from "@/api/notifications/types";
import type { ArticleListItem } from "@/api/articles/types";
import type { ArticleId, InterestId, UserId } from "@/types/ids";

type Options = {
  userId: UserId;
  onNavigated?: () => void;
  // 댓글 좋아요 알림: 페이지 이동 없이 기사 상세 팝업을 띄운다
  onOpenArticle: (article: ArticleListItem) => void;
};

/* 알림을 눌렀을 때 관련 화면으로 이동한다.
 * - 관심사 알림: 해당 관심사로 필터한 기사 목록
 * - 댓글 좋아요 알림: 현재 페이지는 그대로 두고 댓글이 달린 기사의 상세 팝업
 * - 라운지 글 댓글·좋아요 알림: 해당 라운지 글 상세 */
export const useNotificationNavigation = ({
  userId,
  onNavigated,
  onOpenArticle,
}: Options) => {
  const navigate = useNavigate();

  return useCallback(
    async (item: NotificationsItem) => {
      if (item.resourceType === "interest") {
        const params = new URLSearchParams({
          interestId: item.resourceId as InterestId,
        });
        onNavigated?.();
        navigate(`/articles?${params.toString()}`);
        return;
      }

      if (item.resourceType === "lounge_post") {
        onNavigated?.();
        navigate(`/lounges/posts/${item.resourceId}`);
        return;
      }

      const articleId = item.articleId as ArticleId | null | undefined;
      if (!articleId) {
        toast.info("이 알림은 이동할 기사 정보가 없어요.");
        return;
      }
      try {
        const article = await getArticle(articleId, userId);
        onNavigated?.();
        onOpenArticle(article);
      } catch {
        toast.error("기사를 찾을 수 없습니다. 삭제된 기사일 수 있어요.");
      }
    },
    [navigate, onNavigated, onOpenArticle, userId],
  );
};
