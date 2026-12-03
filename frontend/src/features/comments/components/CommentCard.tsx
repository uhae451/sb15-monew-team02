import likeDefault from "@/assets/icons/like-default.svg";
import likeActive from "@/assets/icons/like-active.svg";
import subDirectoryIcon from "@/assets/icons/subdirectory.svg";
import { formatDistanceToNow } from "date-fns";
import { ko } from "date-fns/locale";
import type { CommentId, UserId } from "@/types/ids";
import type { CommentItem } from "@/api/comments/types";
import Input from "@/shared/components/Input";
import Textarea from "@/shared/components/Textarea";
import Button from "@/shared/components/button/Button";
import { useRef, useState } from "react";
import kebabIcon from "@/assets/icons/kebab-menu-20.svg";
import { useClosePopup } from "@/shared/hooks/useClosePopup";
import Dropdown from "@/shared/components/dropdown";

interface CommentCardProps {
  userNickname: string;
  createdAt: Date;
  likeCount: number;
  content: string;
  isLiked: boolean;
  edited?: boolean;
  commentId: CommentId;
  isMyComment: boolean;
  isReply?: boolean;
  replies?: CommentItem[];
  currentUserId?: UserId;
  onLikeClick: (commentId: CommentId) => void;
  onEditSave: (commentId: CommentId, newContent: string) => void;
  onDelete: (commentId: CommentId) => void;
  onReplySubmit?: (
    parentId: CommentId,
    replyContent: string,
  ) => Promise<void> | void;
  className?: string;
}

export default function CommentCard({
  userNickname,
  createdAt,
  likeCount,
  content,
  isLiked,
  edited = false,
  onLikeClick,
  onEditSave,
  onDelete,
  onReplySubmit,
  commentId,
  isMyComment,
  isReply = false,
  replies = [],
  currentUserId,
  className,
}: CommentCardProps) {
  const [commentValue, setCommentValue] = useState(content);
  const [isEditing, setIsEditing] = useState(false);
  const [isReplying, setIsReplying] = useState(false);
  const [replyValue, setReplyValue] = useState("");
  const [isSubmittingReply, setIsSubmittingReply] = useState(false);
  const [isDropdownOpen, setIsDropdownOpen] = useState(false);
  const kebabRef = useRef<HTMLButtonElement>(null);

  useClosePopup(kebabRef, () => setIsDropdownOpen(false), isDropdownOpen);

  const handleHeartClick = () => {
    onLikeClick(commentId);
  };

  const handleCancelEdit = () => {
    setIsEditing(false);
    setCommentValue(content);
  };

  const handleSaveEdit = () => {
    const trimmed = commentValue.trim();
    if (!trimmed) return;
    if (trimmed === content.trim()) {
      setIsEditing(false);
      return;
    }
    onEditSave(commentId, trimmed);
    setIsEditing(false);
  };

  const handleDropdownChange = (value: string) => {
    setIsDropdownOpen(false);
    if (value === "수정하기") {
      setIsEditing(true);
      setCommentValue(content);
    } else if (value === "삭제하기") {
      onDelete(commentId);
    }
  };

  const handleToggleReply = () => {
    setIsReplying((prev) => !prev);
    setReplyValue("");
  };

  const handleSubmitReply = async () => {
    const trimmed = replyValue.trim();
    if (!trimmed || !onReplySubmit || isSubmittingReply) return;

    setIsSubmittingReply(true);
    try {
      await onReplySubmit(commentId, trimmed);
      setReplyValue("");
      setIsReplying(false);
    } finally {
      setIsSubmittingReply(false);
    }
  };

  return (
    <div
      className={`w-full h-auto rounded-lg ${
        isReply
          ? "bg-gray-50 border border-gray-200 py-3 px-4"
          : "border-gray-300 py-4 px-4 bg-gray-100"
      } ${className || ""}`}
    >
      <div className="flex justify-between pr-1 gap-2 mb-2">
        <div className="gap-1 flex items-center flex-wrap">
          <span className="text-14-m text-gray-500">{userNickname}</span>
          <span className="text-14-m text-gray-500">·</span>
          <span className="text-14-m text-gray-500">
            {formatDistanceToNow(createdAt, { addSuffix: true, locale: ko })}
          </span>
          {edited && (
            <span className="text-12-r text-gray-400">(수정됨)</span>
          )}
          {isMyComment && (
            <span className="ml-1 text-14-m text-cyan-500">내 댓글</span>
          )}
        </div>

        <div className="flex items-center gap-2 shrink-0">
          {/* 본인 댓글이고 수정 모드가 아닐 때 수정 버튼 나오게 */}
          {isMyComment && !isEditing && (
            <button
              ref={kebabRef}
              onClick={() => setIsDropdownOpen((prev) => !prev)}
              className="relative"
            >
              <img src={kebabIcon} className="w-5 h-5" alt="케밥" />
              {isDropdownOpen && (
                <Dropdown
                  items={["수정하기", "삭제하기"]}
                  onChange={handleDropdownChange}
                />
              )}
            </button>
          )}

          <button
            onClick={handleHeartClick}
            className="flex justify-center items-center gap-2"
          >
            {isLiked ? (
              <img src={likeActive} className="w-6 h-6" alt="활성화 하트" />
            ) : (
              <img src={likeDefault} className="w-6 h-6" alt="비활성화 하트" />
            )}
            <p className="text-14-r text-gray-500">{likeCount}</p>
          </button>
        </div>
      </div>

      {isMyComment && isEditing ? (
        <div className="flex items-center gap-2.5 w-full">
          <Input
            inputSize="sm"
            maxLength={500}
            value={commentValue}
            onChange={(e) => setCommentValue(e.target.value)}
            className="flex-1"
          />
          <Button
            variant="tertiary"
            size="sm"
            className="w-16 mt-1"
            onClick={handleCancelEdit}
          >
            취소
          </Button>
          <Button size="sm" className="w-16 mt-1" onClick={handleSaveEdit}>
            수정
          </Button>
        </div>
      ) : (
        <div>
          <p className="text-16-r text-gray-700 whitespace-pre-wrap break-words">
            {content}
          </p>

          {!isReply && onReplySubmit && (
            <div className="mt-2 flex items-center gap-2">
              <button
                type="button"
                onClick={handleToggleReply}
                className="text-12-m text-gray-500 hover:text-cyan-600 cursor-pointer"
              >
                {isReplying ? "답글 취소" : "답글 달기"}
              </button>
              {replies.length > 0 && (
                <span className="text-12-r text-gray-400">
                  · 답글 {replies.length}개
                </span>
              )}
            </div>
          )}
        </div>
      )}

      {!isReply && isReplying && (
        <div className="mt-3 pl-2 flex items-start gap-2">
          <img
            src={subDirectoryIcon}
            className="w-5 h-5 mt-2.5 shrink-0 opacity-60"
            alt="답글"
          />
          <div className="flex-1 flex items-end gap-2">
            <Textarea
              inputSize="sm"
              placeholder="답글을 입력해주세요"
              maxLength={500}
              className="flex-1"
              value={replyValue}
              onChange={(e) => setReplyValue(e.target.value)}
            />
            <Button
              variant="tertiary"
              size="sm"
              className="w-16 shrink-0"
              onClick={handleToggleReply}
            >
              취소
            </Button>
            <Button
              size="sm"
              className="w-20 shrink-0"
              disabled={!replyValue.trim() || isSubmittingReply}
              onClick={handleSubmitReply}
            >
              답글 등록
            </Button>
          </div>
        </div>
      )}

      {!isReply && replies.length > 0 && (
        <div className="mt-3 pl-2 space-y-2">
          {replies.map((reply) => (
            <div key={reply.id} className="flex items-start gap-2">
              <img
                src={subDirectoryIcon}
                className="w-5 h-5 mt-3 shrink-0 opacity-60"
                alt="대댓글"
              />
              <div className="flex-1 min-w-0">
                <CommentCard
                  userNickname={reply.userNickname}
                  createdAt={new Date(reply.createdAt)}
                  likeCount={reply.likeCount}
                  content={reply.content}
                  isLiked={reply.likedByMe}
                  edited={Boolean(reply.edited)}
                  commentId={reply.id}
                  isMyComment={reply.userId === currentUserId}
                  isReply={true}
                  onLikeClick={onLikeClick}
                  onEditSave={onEditSave}
                  onDelete={onDelete}
                />
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
