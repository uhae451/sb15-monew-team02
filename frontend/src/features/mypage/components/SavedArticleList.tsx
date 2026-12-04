import NewsCard from "@/features/articles/components/NewsCard";
import EmptyState from "@/shared/components/EmptyState";
import { useAuthInfo } from "@/features/auth/hooks/useAuthInfo";
import useSavedArticles, {
  ARTICLE_DRAG_TYPE,
} from "@/features/mypage/hooks/useSavedArticles";
import useArticleDetailModal from "@/shared/hooks/useArticleDetailModal";
import ArticleDetailModal from "@/shared/components/modal/ArticleDetailModal";

type Props = {
  selectedFolder: string;
};

export default function SavedArticleList({ selectedFolder }: Props) {
  const { userId } = useAuthInfo();
  const { savedArticles } = useSavedArticles(userId);

  const {
    openModal,
    onClose,
    initialData,
  } = useArticleDetailModal();

  // 선택한 폴더의 기사만 조회
  const filteredArticles =
      selectedFolder === "all"
          ? savedArticles
          : savedArticles.filter(
              (article) => article.folderId === selectedFolder,
          );

  return (
      <>
        {filteredArticles.length === 0 ? (
            <div className="min-h-[600px]">
              <EmptyState message="아직 저장한 기사가 없습니다." />
            </div>
        ) : (
            <ul className="flex flex-col gap-4 divide-y divide-gray-300">
              {filteredArticles.map((article) => (
                  <li
                      key={article.id}
                      draggable
                      className="cursor-grab active:cursor-grabbing"
                      onDragStart={(e) => {
                        e.dataTransfer.setData(
                            ARTICLE_DRAG_TYPE,
                            article.id,
                        );
                        e.dataTransfer.effectAllowed = "move";
                      }}
                  >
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