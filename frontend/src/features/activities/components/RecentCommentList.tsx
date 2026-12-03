import { useUserActivitiesList } from "@/features/activities/hooks/useUserActivitiesList";
import type { ActivityComment } from "@/api/user-activities/types";
import CommentHistoryCard from "@/features/comments/components/CommentHistoryCard";
import EmptyState from "@/shared/components/EmptyState";
import Skeleton from "@/shared/components/Skeleton";
import { useAuthInfo } from "@/features/auth/hooks/useAuthInfo";
import { toast } from "react-toastify";
import { getArticle } from "@/api/articles";
import type { ArticleId } from "@/types/ids";
import useArticleDetailModal from "@/shared/hooks/useArticleDetailModal";
import ArticleDetailModal from "@/shared/components/modal/ArticleDetailModal";

export default function RecentCommentList() {
  const { items, error, loading, empty } = useUserActivitiesList(
    "recentComments",
    10,
  );
  const { userId } = useAuthInfo();
  const {
    openModal: detailOpenModal,
    onClose: detailOnClose,
    initialData: detailData,
  } = useArticleDetailModal();

  // 댓글을 누르면 페이지 이동 없이 댓글이 달린 기사의 상세 모달을 띄운다.
  // 기사를 먼저 조회해서 삭제된 기사면 모달 대신 토스트를 보여준다.
  const handleCommentClick = async (articleId: ArticleId) => {
    if (!userId) return;
    try {
      const article = await getArticle(articleId, userId);
      detailOpenModal(article);
    } catch {
      toast.error("기사를 찾을 수 없습니다. 삭제된 기사일 수 있어요.");
    }
  };

  if (error) {
    return <p className="text-14-r text-error">{error}</p>;
  }
  if (loading) {
    return <Skeleton height="132px" />;
  }
  if (empty) {
    return (
      <div className="min-h-[600px]">
        <EmptyState message="아직 작성한 댓글이 없습니다." />
      </div>
    );
  }

  return (
    <>
      <ul className="flex flex-col divide-y divide-gray-300">
        {items.map((c) => {
          const normalized = {
            id: c.id,
            articleId: c.articleId,
            articleTitle: c.articleTitle,
            userId: c.userId,
            userNickname: c.userNickname,
            content: c.content,
            likeCount: c.likeCount,
            createdAt: c.createdAt,
          } satisfies ActivityComment;

          return (
            <li key={c.id}>
              <CommentHistoryCard
                mode="recent"
                isLiked={false}
                {...normalized}
                onClick={() => void handleCommentClick(c.articleId)}
              />
            </li>
          );
        })}
      </ul>
      {detailData && (
        <ArticleDetailModal onClose={detailOnClose} articleId={detailData.id} />
      )}
    </>
  );
}
