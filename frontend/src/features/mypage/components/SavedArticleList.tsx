import NewsCard from "@/features/articles/components/NewsCard";
import EmptyState from "@/shared/components/EmptyState";
import { useAuthInfo } from "@/features/auth/hooks/useAuthInfo";
import useSavedArticles from "@/features/mypage/hooks/useSavedArticles";
import useArticleDetailModal from "@/shared/hooks/useArticleDetailModal";
import ArticleDetailModal from "@/shared/components/modal/ArticleDetailModal";

export default function SavedArticleList() {
  const { userId } = useAuthInfo();

  const { savedArticles } = useSavedArticles(userId);

  const {
    openModal,
    onClose,
    initialData,
  } = useArticleDetailModal();

  return (
      <>
        {savedArticles.length === 0 ? (
            <div className="min-h-[600px]">
              <EmptyState message="아직 저장한 기사가 없습니다." />
            </div>
        ) : (
            <ul className="flex flex-col gap-4 divide-y divide-gray-300">
              {savedArticles.map((article) => (
                  <li key={article.id}>
                    <NewsCard
                        article={article}
                        onClick={() => openModal(article)}
                    />
                  </li>
              ))}
            </ul>
        )}

        {initialData && (
            <ArticleDetailModal
                articleId={initialData.id}
                onClose={onClose}
            />
        )}
      </>
  );
}