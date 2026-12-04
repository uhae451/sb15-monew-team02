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
  const { savedArticles, toggleSavedArticle, isLoading, isPending, error, reload } = useSavedArticles(userId);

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
        {isLoading && <p role="status" className="py-4 text-14-r text-gray-400">저장한 기사를 불러오는 중입니다.</p>}
        {error && (
            <div role="alert" className="py-4 text-14-r text-red-500">
              <p>{error}</p>
              <button type="button" disabled={isLoading} className="mt-2 text-cyan-500"
                      onClick={async () => { await reload(); }}>다시 불러오기</button>
            </div>
        )}
        {!isLoading && !error && filteredArticles.length === 0 ? (
            <div className="min-h-[600px]">
              <EmptyState message="아직 저장한 기사가 없습니다." />
            </div>
        ) : (
            <ul className="flex flex-col gap-4 divide-y divide-gray-300">
              {filteredArticles.map((article) => (
                  <li
                      key={article.id}
                      draggable={!isPending}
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
                        onClick={() => { if (article.available) openModal(article); }}
                    />
                    {!article.available && (
                        <div className="flex items-center justify-between gap-3 pb-4 text-14-r text-gray-400">
                          <span>열람할 수 없는 기사입니다. 기존 메모는 메모 목록에서 관리할 수 있습니다.</span>
                          <button type="button" disabled={isPending} className="shrink-0 text-red-500"
                                  onClick={async () => {
                                    if (isPending) return;
                                    if (article.memo && !window.confirm("기사 저장을 취소하면 작성한 메모도 삭제됩니다. 계속하시겠습니까?")) return;
                                    await toggleSavedArticle(article);
                                  }}>저장 취소</button>
                        </div>
                    )}
                  </li>
              ))}
            </ul>
        )}

        {initialData && savedArticles.find((article) => article.id === initialData.id)?.available !== false && (
            <ArticleDetailModal
                articleId={initialData.id}
                onClose={onClose}
            />
        )}
      </>
  );
}
