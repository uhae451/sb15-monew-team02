import { useCallback, useEffect, useRef, useState } from "react";
import ModalLayout from "@/shared/components/modal/ModalLayout";
import Button from "@/shared/components/button/Button";
import SelectBox from "@/shared/components/SelectBox";
import Textarea from "@/shared/components/Textarea";
import CommentCard from "@/features/comments/components/CommentCard";
import {
  addLikeComment,
  createComment,
  deleteComment,
  deleteLikeComment,
  getComments,
  updateComment,
} from "@/api/comments";
import { useAuthInfo } from "@/features/auth/hooks/useAuthInfo";
import type { ArticleListItem } from "@/api/articles/types";
import type { CommentItem, CommentsOrderBy } from "@/api/comments/types";
import type { ArticleId, CommentId, UserId } from "@/types/ids";
import { toast } from "react-toastify";
import type { SortDirection } from "@/types/direction";
import { format } from "date-fns";
import Label from "@/shared/components/Label";
import commentIcon from "@/assets/icons/comment.svg";
import useConfirmModal from "@/shared/hooks/useConfirmModal";
import ConfirmModal from "@/shared/components/modal/ConfirmModal";
import { addArticleView, getArticle } from "@/api/articles";
import useSavedArticles from "@/features/mypage/hooks/useSavedArticles";
import { authSession } from "@/features/auth/utils/authSession";
import { AUTH_CHANGE } from "@/shared/constants/events";
import { normalizeError } from "@/shared/lib/normalizeError";
import { useNavigate } from "react-router";

interface ArticleDetailModalProps {
  articleId: ArticleId;
  onClose: () => void;
}

// [추가] 메모 입력 상태
type MemoEditor = {
  articleId: ArticleId;
  userId: UserId;
  text: string;
};

const MEMO_MAX_LENGTH = 1000;

export default function ArticleDetailModal({
                                             articleId,
                                             onClose,
                                           }: ArticleDetailModalProps) {
  const [article, setArticle] = useState<ArticleListItem | null>(null);
  const [loadedUserId, setLoadedUserId] = useState<UserId>(null);
  const [articleError, setArticleError] = useState<string | null>(null);
  const [detailReload, setDetailReload] = useState(0);
  // [라운지] 이 기사로 라운지 글쓰기 페이지 이동
  const navigate = useNavigate();
  const commentItems = ["등록순", "좋아요순"];

  const limit = 5;
  const [orderBy, setOrderBy] = useState<CommentsOrderBy>("createdAt");
  const orderByDisplayValue = orderBy === "createdAt" ? "등록순" : "좋아요순";

  const [comments, setComments] = useState<CommentItem[]>([]);
  const [writtenComment, setWrittenComment] = useState("");

  const [isLoading, setIsLoading] = useState(false);
  const [hasNext, setHasNext] = useState(false);
  const [nextCursor, setNextCursor] = useState<string | null>(null);
  const [nextAfter, setNextAfter] = useState<string | null>(null);

  const observerRef = useRef<IntersectionObserver>(null);
  const lastElementRef = useRef<HTMLDivElement>(null);

  const {
    isOpen: isConfirmOpen,
    openModal: openConfirmModal,
    onClose: closeConfirmModal,
    initialData: confirmData,
  } = useConfirmModal();

  const { userId } = useAuthInfo();

  // [추가] 기사 저장 및 메모 관리
  const {
    isArticleSaved,
    toggleSavedArticle,
    getArticleMemo,
    updateArticleMemo,
    deleteArticleMemo,
    savedArticles,
    isLoading: isBookmarkLoading,
    isPending: isBookmarkPending,
    error: bookmarkError,
    reload: reloadBookmarks,
  } = useSavedArticles(userId);

  const isSaved = isArticleSaved(articleId);
  const memo = getArticleMemo(articleId);
  const isUnavailable = savedArticles.find((saved) => saved.id === articleId)?.available === false;

  const [memoEditor, setMemoEditor] =
      useState<MemoEditor | null>(null);

  const activeMemoEditor =
      memoEditor &&
      memoEditor.articleId === articleId &&
      memoEditor.userId === userId
          ? memoEditor
          : null;

  const isMemoEditing = activeMemoEditor !== null;

  // 기존 기사 조회
  useEffect(() => {
    let active = true;
    setArticle(null);
    setArticleError(null);

    if (!userId || isUnavailable) {
      setArticleError(isUnavailable
          ? "열람할 수 없는 기사입니다. 기존 메모는 마이페이지 메모 목록에서 관리할 수 있습니다."
          : "로그인 후 기사를 확인해 주세요.");
      return;
    }

    const handleAuthChange = () => {
      if (authSession.read()?.id === userId) return;
      active = false;
      setArticle(null);
      setMemoEditor(null);
      setComments([]);
      setDetailReload((prev) => prev + 1);
    };
    window.addEventListener(AUTH_CHANGE, handleAuthChange);

    const load = async () => {
      try {
        const response = await getArticle(articleId, userId);
        if (!active || authSession.read()?.id !== userId) return;
        setArticle(response);
        setLoadedUserId(userId);
        if (!response.viewedByMe) {
          try {
            await addArticleView(articleId, userId);
          } catch {
            if (active && authSession.read()?.id === userId) {
              toast.error("기사 조회 기록을 저장하지 못했습니다.");
            }
          }
        }
      } catch (error) {
        if (active && authSession.read()?.id === userId) {
          setArticleError(normalizeError(error).message);
        }
      }
    };
    void load();
    return () => {
      active = false;
      window.removeEventListener(AUTH_CHANGE, handleAuthChange);
    };
  }, [articleId, userId, isUnavailable, detailReload]);

  const fetchInitialData = useCallback(async () => {
    setIsLoading(true);

    if (!article) return;

    try {
      const params = {
        articleId: article.id,
        orderBy,
        direction:
            orderBy === "createdAt"
                ? ("ASC" as SortDirection)
                : ("DESC" as SortDirection),
        limit,
      };

      const response = await getComments(params, userId);

      setComments(response.content);
      setHasNext(response.hasNext);
      setNextCursor(response.nextCursor);
      setNextAfter(response.nextAfter);

      setArticle((prev) =>
          prev && prev.commentCount !== response.totalElements
              ? { ...prev, commentCount: response.totalElements }
              : prev,
      );
    } catch (error) {
      console.error(error);
    } finally {
      setIsLoading(false);
    }
  }, [article, orderBy, userId]);

  const fetchMoreData = useCallback(async () => {
    if (!article || !hasNext || !userId || isLoading) return;

    setIsLoading(true);

    try {
      const params = {
        articleId: article.id,
        orderBy,
        direction:
            orderBy === "createdAt"
                ? ("ASC" as SortDirection)
                : ("DESC" as SortDirection),
        limit,
        cursor: nextCursor || undefined,
        after: nextAfter || undefined,
      };

      const response = await getComments(params, userId);

      setComments((prev) => [...prev, ...response.content]);
      setHasNext(response.hasNext);
      setNextCursor(response.nextCursor);
      setNextAfter(response.nextAfter);
    } catch (error) {
      console.error(error);
    } finally {
      setIsLoading(false);
    }
  }, [
    orderBy,
    limit,
    nextCursor,
    nextAfter,
    article,
    hasNext,
    isLoading,
    userId,
  ]);

  useEffect(() => {
    if (article?.id) {
      setComments([]);
      fetchInitialData();
    }

    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [article?.id, orderBy]);

  useEffect(() => {
    if (isLoading) return;

    if (observerRef.current) {
      observerRef.current.disconnect();
    }

    observerRef.current = new IntersectionObserver(
        (entries) => {
          if (entries[0].isIntersecting && hasNext) {
            fetchMoreData();
          }
        },
        {
          threshold: 0,
          rootMargin: "0px 0px 200px 0px",
        },
    );

    if (lastElementRef.current) {
      observerRef.current.observe(lastElementRef.current);
    }

    return () => {
      if (observerRef.current) {
        observerRef.current.disconnect();
      }
    };
  }, [hasNext, isLoading, fetchMoreData]);

  const handleCloseModal = () => {
    setMemoEditor(null);
    onClose();
  };

  const handleClick = () => {
    if (article) {
      window.open(
          article.sourceUrl,
          "_blank",
          "noopener,noreferrer",
      );
    }
  };

  // 기사 저장 및 저장 취소
  const handleSaveClick = async () => {
    if (!article || article.id !== articleId || !userId || isBookmarkPending || isUnavailable) return;

    // [추가] 메모가 존재하는 기사 저장 취소 시 경고
    if (isSaved && (memo || activeMemoEditor?.text.trim())) {
      const confirmed = window.confirm(
          "기사 저장을 취소하면 작성한 메모도 삭제됩니다. 계속하시겠습니까?",
      );

      if (!confirmed) return;
    }

    if (await toggleSavedArticle(article)) setMemoEditor(null);
  };

  // [추가] 메모 입력창 열기
  const handleMemoClick = () => {
    if (!isSaved || !userId || isBookmarkPending) return;

    if (isMemoEditing) {
      setMemoEditor(null);
      return;
    }

    setMemoEditor({
      articleId,
      userId,
      text: memo,
    });
  };

  // [추가] 메모 저장 및 수정
  const handleSaveMemo = async () => {
    if (!activeMemoEditor || !isSaved || isBookmarkPending) return;

    const text = activeMemoEditor.text.trim();

    if (!text || text.length > MEMO_MAX_LENGTH) return;

    const success = await updateArticleMemo(articleId, text);

    if (success) {
      setMemoEditor(null);
      toast.success("메모가 저장되었습니다.");
    }
  };

  // [추가] 메모 삭제
  const handleDeleteMemo = async () => {
    if (!isSaved || isBookmarkPending) return;
    const confirmed = window.confirm(
        "작성한 메모를 삭제하시겠습니까?",
    );

    if (!confirmed) return;

    const success = await deleteArticleMemo(articleId);

    if (success) {
      setMemoEditor(null);
      toast.success("메모가 삭제되었습니다.");
    }
  };

  const handleApplyFilters = (value: string) => {
    if (value === "등록순") {
      setOrderBy("createdAt");
    } else if (value === "좋아요순") {
      setOrderBy("likeCount");
    }
  };

  const findTargetComment = (
      targetId: CommentId,
  ): CommentItem | undefined => {
    for (const root of comments) {
      if (root.id === targetId) return root;

      const foundReply = root.replies?.find(
          (r) => r.id === targetId,
      );

      if (foundReply) return foundReply;
    }

    return undefined;
  };

  const handleLikeClick = async (commentId: CommentId) => {
    try {
      const comment = findTargetComment(commentId);

      if (!comment) return;

      if (comment.likedByMe) {
        await deleteLikeComment(commentId, userId);
      } else {
        await addLikeComment(commentId, userId);
      }

      await fetchInitialData();
    } catch (error) {
      console.error(error);
    }
  };

  const handleEditSave = async (
      commentId: CommentId,
      newContent: string,
  ) => {
    try {
      await updateComment(
          commentId,
          { content: newContent },
          userId,
      );

      await fetchInitialData();

      toast.success("댓글이 수정되었습니다.");
    } catch (error) {
      console.error(error);
      toast.error("댓글 수정 중 오류가 발생했습니다.");
    }
  };

  const handleAddComment = async (content: string) => {
    if (!article || !content.trim()) return;

    try {
      const params = {
        articleId: article.id,
        userId,
        content: content.trim(),
      };

      await createComment(params);

      setWrittenComment("");
      await fetchInitialData();

      toast.success("댓글 작성 완료");
    } catch (error) {
      console.error(error);
    }
  };

  const handleAddReply = async (
      parentId: CommentId,
      content: string,
  ) => {
    if (!article || !content.trim()) return;

    try {
      await createComment({
        articleId: article.id,
        userId,
        content: content.trim(),
        parentId,
      });

      await fetchInitialData();

      toast.success("답글 작성 완료");
    } catch (error) {
      console.error(error);
      toast.error("답글 작성 중 오류가 발생했습니다.");
      throw error;
    }
  };

  const handleDeleteComment = async (
      commentId: CommentId,
  ) => {
    openConfirmModal({
      title: "댓글 삭제",
      message: "정말 삭제하시겠습니까?",
      onConfirm: async () => {
        try {
          await deleteComment(commentId);

          toast.success("댓글이 삭제되었습니다.");

          await fetchInitialData();
        } catch (error) {
          console.error(error);
          toast.error("댓글 삭제 중 오류가 발생했습니다.");
        }
      },
      confirmText: "삭제",
      cancelText: "취소",
    });
  };

  if (!article || article.id !== articleId || loadedUserId !== userId || isUnavailable || articleError) {
    const message = isUnavailable
        ? "열람할 수 없는 기사입니다. 기존 메모는 마이페이지 메모 목록에서 관리할 수 있습니다."
        : articleError;
    return (
        <ModalLayout isOpen={true} onClose={handleCloseModal} width="w-[894px]">
          <div className="p-6 text-14-r text-gray-500">
            <p role={message ? "alert" : "status"}>{message ?? "기사를 불러오는 중입니다."}</p>
            {message && userId && !isUnavailable && (
                <button type="button" className="mt-3 text-cyan-500"
                        onClick={() => setDetailReload((prev) => prev + 1)}>다시 불러오기</button>
            )}
          </div>
        </ModalLayout>
    );
  }

  const formattedDate = format(
      article.publishDate,
      "yyyy.MM.dd",
  );

  return (
      <>
        <ModalLayout
            isOpen={article !== null}
            onClose={handleCloseModal}
            width="w-[894px]"
            noPadding={true}
            disableClose={isConfirmOpen}
        >
          <div className="h-auto rounded-tr-3xl rounded-tl-3xl pt-10 px-10 pb-6 bg-white">

            {/* 기사 제목 및 상단 버튼 */}
            <div className="flex items-start justify-between gap-4 mb-2 pr-10">

              <div
                  className="text-20-b text-gray-900 min-w-0"
                  dangerouslySetInnerHTML={{
                    __html: article.title,
                  }}
              />

              <div className="flex items-center gap-2 shrink-0">

                {/* [추가] 메모 버튼 */}
                {isSaved && (
                    <Button
                        type="button"
                        size="sm"
                        variant="secondary"
                        className="w-[100px] shrink-0"
                        disabled={isBookmarkPending}
                        onClick={handleMemoClick}
                        aria-expanded={isMemoEditing}
                    >
                      <svg
                          width="18"
                          height="18"
                          viewBox="0 0 24 24"
                          fill="none"
                          stroke="currentColor"
                          strokeWidth="2"
                          strokeLinecap="round"
                          strokeLinejoin="round"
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

                      {memo ? "메모 수정" : "메모"}
                    </Button>
                )}

                {/* 기사 저장 버튼 */}
                <Button
                    type="button"
                    size="sm"
                    variant={isSaved ? "primary" : "secondary"}
                    className="w-[100px] shrink-0"
                    disabled={isBookmarkPending}
                    onClick={handleSaveClick}
                    aria-pressed={isSaved}
                >
                  <svg
                      width="18"
                      height="18"
                      viewBox="0 0 24 24"
                      fill={isSaved ? "currentColor" : "none"}
                      stroke="currentColor"
                      strokeWidth="2"
                      strokeLinejoin="round"
                      aria-hidden="true"
                  >
                    <path d="M5 3H19V21L12 16L5 21Z" />
                  </svg>

                  {isSaved ? "저장됨" : "저장"}
                </Button>

              </div>
            </div>

            {isBookmarkLoading && <p role="status" className="mb-3 text-12-r text-gray-400">저장 정보를 불러오는 중입니다.</p>}
            {isBookmarkPending && !isBookmarkLoading && !bookmarkError && <p role="status" className="mb-3 text-12-r text-gray-400">변경 사항을 저장하는 중입니다.</p>}
            {bookmarkError && (
                <div role="alert" className="mb-3 text-12-r text-red-500">
                  <p>{bookmarkError}</p>
                  <button type="button" disabled={isBookmarkLoading} className="mt-1 text-cyan-500"
                          onClick={async () => { await reloadBookmarks(); }}>다시 불러오기</button>
                </div>
            )}

            {/* 기사 정보 */}
            <div className="flex items-center gap-4 pb-6 mb-6 border-b border-gray-200">
              <Label label={article.source} />

              <div className="flex items-center gap-3">
              <span className="text-14-r text-gray-400">
                {formattedDate}
              </span>

                <span className="text-gray-300">|</span>

                <div className="flex items-center gap-1">
                <span className="text-14-r text-gray-400">
                  읽음
                </span>

                  <span className="text-14-r text-gray-400">
                  {article.viewCount}
                </span>
                </div>

                <span className="text-gray-300">|</span>

                <div className="flex items-center gap-1">
                  <img
                      src={commentIcon}
                      className="w-5 h-5"
                      alt="댓글"
                  />

                  <span className="text-14-r text-gray-400">
                  {article.commentCount}
                </span>
                </div>
              </div>
            </div>

            {/* 기사 요약 */}
            <div className="text-18-r text-gray-500 mb-6">
            <span
                dangerouslySetInnerHTML={{
                  __html: article.summary,
                }}
            />
            </div>

            {/* 원본 기사 이동 */}
            <div className="mt-4 mb-6">
              <Button
                  size="sm"
                  className="w-[162px]"
                  variant="secondary"
                  onClick={handleClick}
              >
                전체 기사 보러가기 →
              </Button>

              {/* [라운지] 이 기사로 라운지에 글쓰기 */}
              <Button
                  size="sm"
                  className="w-[162px] ml-2"
                  variant="secondary"
                  onClick={() => {
                    handleCloseModal();
                    navigate(`/lounges/write?articleId=${article.id}`);
                  }}
              >
                라운지에 글쓰기
              </Button>
            </div>

            {/* [추가] 개인 메모 영역 */}
            {isSaved && (isMemoEditing || memo) && (
                <div className="bg-gray-100 border border-gray-200 rounded-xl p-5 mb-6">

                  <div className="flex items-center justify-between mb-3">
                    <div className="flex items-center gap-2">
                      <svg
                          width="20"
                          height="20"
                          viewBox="0 0 24 24"
                          fill="none"
                          stroke="currentColor"
                          strokeWidth="1.8"
                          strokeLinecap="round"
                          strokeLinejoin="round"
                          className="text-cyan-500"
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

                      <span className="text-16-sb text-gray-900">
                    나의 메모
                  </span>
                    </div>

                    <span className="text-12-r text-gray-400">
                  나만 볼 수 있습니다.
                </span>
                  </div>

                  {/* 메모 작성 및 수정 화면 */}
                  {activeMemoEditor ? (
                      <>
                  <textarea
                      className="w-full min-h-[120px] resize-y rounded-lg bg-white border border-gray-200 p-3 text-14-r text-gray-700 outline-none focus:border-cyan-500"
                      placeholder="기사에 대한 생각이나 중요한 내용을 기록해 보세요."
                      maxLength={MEMO_MAX_LENGTH}
                      value={activeMemoEditor.text}
                      disabled={isBookmarkPending}
                      onChange={(e) =>
                          setMemoEditor({
                            ...activeMemoEditor,
                            text: e.target.value,
                          })
                      }
                      autoFocus
                  />

                        <div className="flex items-center justify-between mt-3">
                    <span className="text-12-r text-gray-400">
                      {activeMemoEditor.text.length} / {MEMO_MAX_LENGTH}
                    </span>

                          <div className="flex items-center gap-2">

                            <Button
                                type="button"
                                size="sm"
                                variant="secondary"
                                className="w-[80px]"
                                disabled={isBookmarkPending}
                                onClick={() => setMemoEditor(null)}
                            >
                              취소
                            </Button>

                            <Button
                                type="button"
                                size="sm"
                                className="w-[110px]"
                                disabled={isBookmarkPending || !activeMemoEditor.text.trim()}
                                onClick={handleSaveMemo}
                            >
                              메모 저장
                            </Button>

                          </div>
                        </div>
                      </>
                  ) : (
                      <>
                        {/* 저장된 메모 조회 */}
                        <div className="bg-white rounded-lg p-4 text-14-r text-gray-700 whitespace-pre-wrap break-words">
                          {memo}
                        </div>

                        <div className="flex justify-end items-center gap-4 mt-3">

                          <button
                              type="button"
                              disabled={isBookmarkPending}
                              className="text-14-m text-cyan-500 hover:text-cyan-600"
                              onClick={handleMemoClick}
                          >
                            수정
                          </button>

                          <button
                              type="button"
                              disabled={isBookmarkPending}
                              className="text-14-m text-red-500 hover:text-red-600"
                              onClick={handleDeleteMemo}
                          >
                            삭제
                          </button>

                        </div>
                      </>
                  )}
                </div>
            )}
          </div>

          {/* 기존 댓글 영역 */}
          <div className="rounded-br-3xl rounded-bl-3xl pt-3 px-10 pb-8 bg-gray-100">

            <div className="mb-2 w-[110px]">
              <SelectBox
                  items={commentItems}
                  value={orderByDisplayValue}
                  onChange={handleApplyFilters}
                  placeholder="등록순"
                  noBorder={true}
                  textClassName="text-14-m text-gray-400"
                  noBackground={true}
              />
            </div>

            <div className="flex items-end gap-2.5 mb-2">
              <Textarea
                  placeholder="댓글을 입력해주세요"
                  maxLength={500}
                  className="flex-1"
                  value={writtenComment}
                  onChange={(e) =>
                      setWrittenComment(e.target.value)
                  }
              />

              <Button
                  className="w-[92px] shrink-0"
                  onClick={() =>
                      handleAddComment(writtenComment)
                  }
              >
                댓글 작성
              </Button>
            </div>

            <div>
              {comments.map((comment, index) => (
                  <div
                      key={comment.id}
                      ref={
                        index === comments.length - 1
                            ? lastElementRef
                            : null
                      }
                  >
                    <CommentCard
                        userNickname={comment.userNickname}
                        createdAt={new Date(comment.createdAt)}
                        likeCount={comment.likeCount}
                        content={comment.content}
                        isLiked={comment.likedByMe}
                        edited={Boolean(comment.edited)}
                        replies={comment.replies ?? []}
                        currentUserId={userId}
                        onLikeClick={handleLikeClick}
                        onEditSave={handleEditSave}
                        onReplySubmit={handleAddReply}
                        commentId={comment.id}
                        isMyComment={comment.userId === userId}
                        onDelete={handleDeleteComment}
                    />
                  </div>
              ))}
            </div>
          </div>
        </ModalLayout>

        {confirmData && (
            <ConfirmModal
                isOpen={isConfirmOpen}
                onClose={closeConfirmModal}
                onConfirm={confirmData.onConfirm}
                title={confirmData.title}
                message={confirmData.message}
                confirmText={confirmData.confirmText}
                cancelText={confirmData.cancelText}
            />
        )}
      </>
  );
}
