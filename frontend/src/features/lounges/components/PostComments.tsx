import { useEffect, useState } from "react";
import { createPostComment, deletePostComment, getPostComments } from "@/api/lounges";
import type { PostComment } from "@/api/lounges/types";
import Button from "@/shared/components/button/Button";
import { formatTimeAgo } from "@/shared/utils/formatTimeAgo";
import { toastApiError } from "@/shared/utils/toastApiError";
import type { UserId } from "@/types/ids";

type Props = {
  postId: string;
  userId: UserId;
  onCountChange: (delta: number) => void;
};

/* 댓글 · 답글(1단계까지) */
export default function PostComments({ postId, userId, onCountChange }: Props) {
  const [comments, setComments] = useState<PostComment[]>([]);
  const [content, setContent] = useState("");
  const [replyTo, setReplyTo] = useState<string | null>(null);
  const [replyContent, setReplyContent] = useState("");
  const [version, setVersion] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    getPostComments(postId, controller.signal)
      .then(setComments)
      .catch((error) => {
        if (!controller.signal.aborted) toastApiError(error);
      });
    return () => controller.abort();
  }, [postId, version]);

  const submit = async (text: string, parentId: string | null) => {
    if (!text.trim()) return;
    try {
      await createPostComment(postId, { content: text.trim(), parentId });
      onCountChange(1);
      setVersion((v) => v + 1);
      if (parentId) {
        setReplyTo(null);
        setReplyContent("");
      } else {
        setContent("");
      }
    } catch (error) {
      toastApiError(error);
    }
  };

  const remove = async (commentId: string) => {
    try {
      await deletePostComment(commentId);
      onCountChange(-1);
      setVersion((v) => v + 1);
    } catch (error) {
      toastApiError(error);
    }
  };

  const roots = comments.filter((comment) => comment.parentId === null);
  const repliesOf = (id: string) => comments.filter((comment) => comment.parentId === id);

  const renderComment = (comment: PostComment, isReply: boolean) => (
    <div key={comment.id} className={`flex flex-col gap-1 py-3 ${isReply ? "pl-8" : ""}`}>
      {comment.deleted ? (
        <p className="text-14-r text-gray-400">삭제된 댓글입니다.</p>
      ) : (
        <>
          <div className="flex items-center gap-2 text-12-m text-gray-500">
            {isReply && <span>↳</span>}
            <span className="text-14-sb text-gray-800">{comment.author.nickname}</span>
            <span>{formatTimeAgo(comment.createdAt)}</span>
          </div>
          <p className="text-14-r text-gray-800 whitespace-pre-line">{comment.content}</p>
          <div className="flex gap-3 text-12-m text-gray-500">
            {!isReply && (
              <button type="button" onClick={() => setReplyTo(replyTo === comment.id ? null : comment.id)}>
                답글
              </button>
            )}
            {comment.author.id === userId && (
              <button type="button" onClick={() => void remove(comment.id)}>
                삭제
              </button>
            )}
          </div>
        </>
      )}
      {replyTo === comment.id && (
        <div className="flex gap-2 pt-2 pl-8">
          <input
            value={replyContent}
            onChange={(e) => setReplyContent(e.target.value)}
            maxLength={500}
            placeholder="답글을 입력하세요"
            className="flex-1 rounded-[10px] border border-gray-200 px-3 text-14-r h-[40px]"
          />
          <Button size="sm" className="px-4" onClick={() => void submit(replyContent, comment.id)}>
            등록
          </Button>
        </div>
      )}
    </div>
  );

  return (
    <section className="flex flex-col rounded-[12px] border border-gray-200 bg-white p-5">
      <h3 className="text-16-sb text-gray-900">댓글</h3>
      <div className="flex gap-2 py-3">
        <input
          value={content}
          onChange={(e) => setContent(e.target.value)}
          maxLength={500}
          placeholder="댓글을 입력하세요"
          className="flex-1 rounded-[10px] border border-gray-200 px-3 text-14-r h-[40px]"
        />
        <Button size="sm" className="px-4" onClick={() => void submit(content, null)}>
          등록
        </Button>
      </div>
      <div className="divide-y divide-gray-100">
        {roots.map((comment) => (
          <div key={comment.id}>
            {renderComment(comment, false)}
            {repliesOf(comment.id).map((reply) => renderComment(reply, true))}
          </div>
        ))}
        {roots.length === 0 && <p className="py-6 text-center text-14-r text-gray-400">첫 댓글을 남겨 보세요.</p>}
      </div>
    </section>
  );
}
