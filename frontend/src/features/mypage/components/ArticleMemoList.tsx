import { useState } from "react";
import { format } from "date-fns";
import { toast } from "react-toastify";
import { useAuthInfo } from "@/features/auth/hooks/useAuthInfo";
import useSavedArticles from "@/features/mypage/hooks/useSavedArticles";
import useArticleDetailModal from "@/shared/hooks/useArticleDetailModal";
import ArticleDetailModal from "@/shared/components/modal/ArticleDetailModal";
import EmptyState from "@/shared/components/EmptyState";
import Button from "@/shared/components/button/Button";
import type { ArticleId } from "@/types/ids";

const MEMO_MAX_LENGTH = 1000;

// 기사 제목의 HTML 태그 제거
function getPlainText(value: string) {
  const document = new DOMParser().parseFromString(
      value,
      "text/html",
  );

  return document.body.textContent ?? "";
}

// 메모 날짜 변환
function formatMemoDate(value?: string | null) {
  if (!value) return null;

  const date = new Date(value);

  if (Number.isNaN(date.getTime())) return null;

  return format(date, "yyyy.MM.dd HH:mm");
}

export default function ArticleMemoList() {
  const { userId } = useAuthInfo();

  const {
    memoArticles,
    folders,
    updateArticleMemo,
    deleteArticleMemo,
    isLoading,
    isPending,
    error,
    reload,
  } = useSavedArticles(userId);

  const {
    openModal,
    onClose,
    initialData,
  } = useArticleDetailModal();

  // 검색 및 정렬 상태
  const [searchKeyword, setSearchKeyword] = useState("");
  const [sortOrder, setSortOrder] = useState("updated");

  // 메모 수정 상태
  const [editingArticleId, setEditingArticleId] =
      useState<ArticleId | null>(null);

  const [editingMemo, setEditingMemo] = useState("");

  // 폴더 이름 조회
  const getFolderName = (folderId: string | null) => {
    return folders.find(
        (folder) => folder.id === folderId,
    )?.name;
  };

  // 검색 및 정렬
  const keyword = searchKeyword.trim().toLowerCase();

  const filteredArticles = memoArticles
  .filter((article) => {
    const title = getPlainText(
        article.title,
    ).toLowerCase();

    const memo = (article.memo ?? "").toLowerCase();

    const folderName = (
        getFolderName(article.folderId) ?? ""
    ).toLowerCase();

    return (
        title.includes(keyword) ||
        memo.includes(keyword) ||
        folderName.includes(keyword) ||
        article.source.toLowerCase().includes(keyword)
    );
  })
  .sort((a, b) => {
    const aDate =
        sortOrder === "created"
            ? a.memoCreatedAt
            : a.memoUpdatedAt;

    const bDate =
        sortOrder === "created"
            ? b.memoCreatedAt
            : b.memoUpdatedAt;

    return (
        (bDate ? Date.parse(bDate) || 0 : 0) -
        (aDate ? Date.parse(aDate) || 0 : 0)
    );
  });

  // 메모 수정 시작
  const handleEditMemo = (
      articleId: ArticleId,
      memo: string,
  ) => {
    if (isPending) return;
    setEditingArticleId(articleId);
    setEditingMemo(memo);
  };

  // 메모 수정 취소
  const handleCancelEdit = () => {
    setEditingArticleId(null);
    setEditingMemo("");
  };

  // 메모 수정 저장
  const handleSaveMemo = async (articleId: ArticleId) => {
    if (isPending) return;
    const content = editingMemo.trim();

    if (!content || content.length > MEMO_MAX_LENGTH) {
      return;
    }

    const success = await updateArticleMemo(
        articleId,
        content,
    );

    if (success) {
      handleCancelEdit();
      toast.success("메모가 수정되었습니다.");
    }
  };

  // 메모 삭제
  const handleDeleteMemo = async (articleId: ArticleId) => {
    if (isPending) return;
    const confirmed = window.confirm(
        "작성한 메모를 삭제하시겠습니까? 저장한 기사는 유지됩니다.",
    );

    if (!confirmed) return;

    const success = await deleteArticleMemo(articleId);

    if (success) {
      if (editingArticleId === articleId) {
        handleCancelEdit();
      }

      toast.success("메모가 삭제되었습니다.");
    }
  };

  return (
      <div className="flex flex-col gap-4 w-full pt-4">

        {/* 메모 개수 및 검색 영역 */}
        <div className="flex items-center justify-between gap-4">

          <div className="flex items-center gap-2">
          <span className="text-18-sb text-gray-900">
            나의 메모
          </span>

            <span className="text-18-sb text-cyan-500">
            {memoArticles.length}개
          </span>
          </div>

          <div className="flex items-center gap-2">

            {/* 메모 검색 */}
            <div className="flex items-center gap-2 bg-white border border-gray-200 rounded-lg px-3 py-2">

              <svg
                  width="20"
                  height="20"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="1.8"
                  strokeLinecap="round"
                  className="text-gray-400"
                  aria-hidden="true"
              >
                <circle cx="11" cy="11" r="7" />
                <path d="m16 16 4 4" />
              </svg>

              <input
                  type="text"
                  placeholder="메모 검색"
                  aria-label="메모 검색"
                  value={searchKeyword}
                  onChange={(e) =>
                      setSearchKeyword(e.target.value)
                  }
                  className="w-[180px] outline-none text-14-r bg-transparent"
              />

              {searchKeyword && (
                  <button
                      type="button"
                      aria-label="검색어 초기화"
                      className="text-gray-400 hover:text-gray-700"
                      onClick={() => setSearchKeyword("")}
                  >
                    ×
                  </button>
              )}
            </div>

            {/* 메모 정렬 */}
            <select
                aria-label="메모 정렬"
                value={sortOrder}
                onChange={(e) =>
                    setSortOrder(e.target.value)
                }
                className="bg-white border border-gray-200 rounded-lg px-3 py-2 text-14-r text-gray-500 outline-none"
            >
              <option value="updated">최근 수정순</option>
              <option value="created">최근 작성순</option>
            </select>

          </div>
        </div>

        {isLoading && <p role="status" className="text-14-r text-gray-400">메모를 불러오는 중입니다.</p>}
        {error && (
            <div role="alert" className="text-14-r text-red-500">
              <p>{error}</p>
              <button type="button" disabled={isLoading} className="mt-2 text-cyan-500"
                      onClick={async () => { await reload(); }}>다시 불러오기</button>
            </div>
        )}

        {/* 검색 결과 개수 */}
        {searchKeyword.trim() && (
            <div className="text-14-r text-gray-400">
              검색 결과 {filteredArticles.length}개
            </div>
        )}

        {/* 저장된 메모가 없는 경우 */}
        {!isLoading && !error && filteredArticles.length === 0 ? (
            <div className="min-h-[500px]">
              <EmptyState
                  message={
                    searchKeyword.trim()
                        ? "검색 결과가 없습니다."
                        : "아직 작성한 메모가 없습니다."
                  }
              />
            </div>
        ) : (

            /* 메모 카드 목록 */
            <ul className="flex flex-col gap-4">

              {filteredArticles.map((article) => {
                const folderName = getFolderName(
                    article.folderId,
                );

                const isEditing =
                    editingArticleId === article.id;

                const createdAt = formatMemoDate(
                    article.memoCreatedAt,
                );

                const updatedAt = formatMemoDate(
                    article.memoUpdatedAt,
                );

                return (
                    <li
                        key={article.id}
                        className="bg-white border border-gray-200 rounded-2xl p-6"
                    >

                      {/* 기사 제목 */}
                      <div className="flex items-start gap-3 mb-3">

                        <svg
                            width="22"
                            height="22"
                            viewBox="0 0 24 24"
                            fill="none"
                            stroke="currentColor"
                            strokeWidth="1.8"
                            strokeLinejoin="round"
                            strokeLinecap="round"
                            className="text-cyan-500 shrink-0"
                            aria-hidden="true"
                        >
                          <rect
                              x="4"
                              y="3"
                              width="16"
                              height="18"
                              rx="2"
                          />
                          <path d="M8 8h8M8 12h8M8 16h5" />
                        </svg>

                        <button
                            type="button"
                            disabled={!article.available}
                            className="text-left text-18-sb text-gray-900 hover:text-cyan-500 break-words min-w-0"
                            onClick={() => { if (article.available) openModal(article); }}
                        >
                          {getPlainText(article.title)}
                        </button>
                      </div>

                      {/* 기사 출처 및 폴더 */}
                      <div className="flex items-center gap-3 mb-4 text-14-r text-gray-400">

                        <span>{article.source}</span>
                        {!article.available && <span>열람 불가 · 메모 관리 가능</span>}

                        {folderName && (
                            <>
                              <span>|</span>

                              <div className="flex items-center gap-1.5">

                                <svg
                                    width="16"
                                    height="16"
                                    viewBox="0 0 24 24"
                                    fill="none"
                                    stroke="currentColor"
                                    strokeWidth="1.8"
                                    strokeLinejoin="round"
                                    aria-hidden="true"
                                >
                                  <path d="M3 7V5h6l3 3h9v13H3Z" />
                                </svg>

                                <span>{folderName}</span>

                              </div>
                            </>
                        )}
                      </div>

                      {/* 메모 수정 화면 */}
                      {isEditing ? (
                          <div className="bg-gray-100 rounded-xl p-4">

                    <textarea
                        value={editingMemo}
                        disabled={isPending}
                        onChange={(e) =>
                            setEditingMemo(e.target.value)
                        }
                        maxLength={MEMO_MAX_LENGTH}
                        autoFocus
                        aria-label="메모 수정"
                        className="w-full min-h-[120px] resize-y border border-gray-200 rounded-lg bg-white p-3 text-14-r text-gray-700 outline-none focus:border-cyan-500"
                    />

                            <div className="flex items-center justify-between mt-3">

                      <span className="text-12-r text-gray-400">
                        {editingMemo.length} / {MEMO_MAX_LENGTH}
                      </span>

                              <div className="flex items-center gap-2">

                                <Button
                                    type="button"
                                    size="sm"
                                    variant="secondary"
                                    disabled={isPending}
                                    className="w-[80px]"
                                    onClick={handleCancelEdit}
                                >
                                  취소
                                </Button>

                                <Button
                                    type="button"
                                    size="sm"
                                    className="w-[100px]"
                                    disabled={isPending || !editingMemo.trim()}
                                    onClick={async () => { await handleSaveMemo(article.id); }}
                                >
                                  메모 저장
                                </Button>

                              </div>
                            </div>
                          </div>
                      ) : (

                          /* 저장된 메모 내용 */
                          <div className="bg-gray-100 rounded-xl p-4 text-14-r text-gray-700 whitespace-pre-wrap break-words leading-relaxed">
                            {article.memo}
                          </div>

                      )}

                      {/* 작성일 및 관리 버튼 */}
                      <div className="flex flex-wrap items-center justify-between gap-3 mt-4">

                        <div className="flex flex-col gap-1 text-12-r text-gray-400">

                    <span>
                      작성일: {createdAt ?? "기록 없음"}
                    </span>

                          {updatedAt &&
                              updatedAt !== createdAt && (
                                  <span>
                          수정일: {updatedAt}
                        </span>
                              )}

                        </div>

                        <div className="flex items-center gap-4">

                          <button
                              type="button"
                              disabled={!article.available}
                              className="text-14-m text-cyan-500 hover:text-cyan-600"
                              onClick={() => { if (article.available) openModal(article); }}
                          >
                            {article.available ? "기사 보기" : "열람 불가"}
                          </button>

                          {!isEditing && (
                              <button
                                  type="button"
                                  disabled={isPending}
                                  className="text-14-m text-cyan-500 hover:text-cyan-600"
                                  onClick={() =>
                                      handleEditMemo(
                                          article.id,
                                          article.memo ?? "",
                                      )
                                  }
                              >
                                수정
                              </button>
                          )}

                          <button
                              type="button"
                              disabled={isPending}
                              className="text-14-m text-red-500 hover:text-red-600"
                              onClick={async () => { await handleDeleteMemo(article.id); }}
                          >
                            삭제
                          </button>

                        </div>
                      </div>
                    </li>
                );
              })}
            </ul>
        )}

        {/* 기존 기사 상세 팝업 재사용 */}
        {initialData && memoArticles.find((article) => article.id === initialData.id)?.available !== false && (
            <ArticleDetailModal
                articleId={initialData.id}
                onClose={onClose}
            />
        )}
      </div>
  );
}
