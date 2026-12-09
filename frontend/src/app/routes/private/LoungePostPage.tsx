import { useEffect, useState } from "react";
import { Link, useLocation, useNavigate, useParams } from "react-router";
import { deletePost, getPost, likePost, unlikePost, updatePost } from "@/api/lounges";
import type { LoungePost } from "@/api/lounges/types";
import PollView from "@/features/lounges/components/PollView";
import PostComments from "@/features/lounges/components/PostComments";
import Button from "@/shared/components/button/Button";
import { useAuthInfo } from "@/features/auth/hooks/useAuthInfo";
import { formatTimeAgo } from "@/shared/utils/formatTimeAgo";
import { toastApiError } from "@/shared/utils/toastApiError";

/* 글 상세: 게시된 라운지, 인용 기사, 투표, 좋아요, 댓글·답글. 작성자는 제목·내용을 고치고 지울 수 있다 */
export default function LoungePostPage() {
  const { postId = "" } = useParams();
  const { userId } = useAuthInfo();
  const navigate = useNavigate();
  const location = useLocation();
  const fromLoungeId = (location.state as { fromLoungeId?: string } | null)?.fromLoungeId;
  const [post, setPost] = useState<LoungePost | null>(null);
  const [editing, setEditing] = useState<{ title: string; content: string } | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    getPost(postId, controller.signal)
      .then(setPost)
      .catch((error) => {
        if (!controller.signal.aborted) toastApiError(error);
      });
    return () => controller.abort();
  }, [postId, userId]);

  if (!post) return null;

  // 라운지 화면에서 열었으면 그 라운지로, 아니면(인기 글, 알림, 주소 직접 입력) 글이 올라간 첫 라운지로 돌아간다
  const backLounge = post.lounges.find((lounge) => lounge.id === fromLoungeId) ?? post.lounges[0];
  const goBack = () => {
    if (fromLoungeId && backLounge?.id === fromLoungeId) {
      navigate(-1); // 보던 라운지 화면으로 그대로 돌아간다
      return;
    }
    navigate(backLounge ? `/lounges/${backLounge.id}` : "/lounges");
  };

  const toggleLike = async () => {
    try {
      const result = post.likedByMe ? await unlikePost(post.id) : await likePost(post.id);
      setPost({ ...post, likeCount: result.likeCount, likedByMe: result.likedByMe });
    } catch (error) {
      toastApiError(error);
    }
  };

  const saveEdit = async () => {
    if (!editing || !editing.title.trim() || !editing.content.trim()) return;
    try {
      const updated = await updatePost(post.id, { title: editing.title.trim(), content: editing.content.trim() });
      setPost({ ...post, title: updated.title, content: updated.content, editedAt: updated.editedAt });
      setEditing(null);
    } catch (error) {
      toastApiError(error);
    }
  };

  const remove = async () => {
    if (!window.confirm("글을 삭제할까요?")) return;
    try {
      await deletePost(post.id);
      navigate(post.lounges[0] ? `/lounges/${post.lounges[0].id}` : "/lounges");
    } catch (error) {
      toastApiError(error);
    }
  };

  return (
    <div className="mx-auto flex w-full max-w-[800px] flex-col gap-4 pb-16">
      <button
        type="button"
        onClick={goBack}
        className="w-fit text-14-sb text-gray-500 hover:text-cyan-600"
      >
        ← {backLounge ? `#${backLounge.name} 라운지로` : "라운지 홈으로"}
      </button>
      <article className="flex flex-col gap-4 rounded-[16px] border border-gray-200 bg-white p-6">
        <div className="flex flex-wrap gap-2">
          {post.lounges.map((lounge) => (
            <Link
              key={lounge.id}
              to={`/lounges/${lounge.id}`}
              className="rounded-full bg-cyan-100 px-3 py-1 text-12-sb text-cyan-700 hover:bg-cyan-200"
            >
              #{lounge.name}
            </Link>
          ))}
        </div>
        {editing ? (
          <input
            value={editing.title}
            onChange={(e) => setEditing({ ...editing, title: e.target.value })}
            maxLength={100}
            aria-label="제목 수정"
            className="h-[48px] rounded-[10px] border border-gray-200 px-3 text-20-b text-gray-900 outline-none focus:border-cyan-500"
          />
        ) : (
          <h1 className="text-24-b text-gray-900">{post.title}</h1>
        )}
        <div className="flex items-center gap-3 text-14-m text-gray-500">
          <span className="text-gray-800">{post.author.nickname}</span>
          <span>{formatTimeAgo(post.createdAt)}</span>
          {post.editedAt && <span>(수정됨)</span>}
          {post.author.id === userId && !editing && (
            <div className="ml-auto flex gap-3 text-12-m">
              <button
                type="button"
                className="text-gray-500 hover:text-cyan-600"
                onClick={() => setEditing({ title: post.title, content: post.content })}
              >
                수정
              </button>
              <button type="button" className="text-gray-500 hover:text-error" onClick={() => void remove()}>
                삭제
              </button>
            </div>
          )}
        </div>
        <a
          href={post.article.sourceUrl}
          target="_blank"
          rel="noreferrer"
          className="flex flex-col gap-1 rounded-[12px] border border-gray-200 bg-gray-50 px-4 py-3 hover:border-cyan-400"
        >
          <span className="text-12-m text-gray-500">📰 인용 기사 · {post.article.source}</span>
          <span className="text-16-sb text-gray-900">{post.article.title}</span>
          <span className="text-14-r text-gray-600 line-clamp-2">{post.article.summary}</span>
        </a>
        {editing ? (
          <div className="flex flex-col gap-2">
            <textarea
              value={editing.content}
              onChange={(e) => setEditing({ ...editing, content: e.target.value })}
              maxLength={2000}
              rows={8}
              aria-label="내용 수정"
              className="resize-y rounded-[10px] border border-gray-200 px-3 py-2 text-16-r text-gray-800 outline-none focus:border-cyan-500"
            />
            <p className="text-12-m text-gray-400">인용 기사, 올린 라운지, 투표는 바꿀 수 없어요.</p>
            <div className="flex justify-end gap-2">
              <Button size="sm" variant="secondary" className="w-[90px]" onClick={() => setEditing(null)}>
                취소
              </Button>
              <Button
                size="sm"
                className="w-[90px]"
                disabled={!editing.title.trim() || !editing.content.trim()}
                onClick={() => void saveEdit()}
              >
                저장
              </Button>
            </div>
          </div>
        ) : (
          <p className="text-16-r text-gray-800 whitespace-pre-line">{post.content}</p>
        )}
        <button
          type="button"
          onClick={() => void toggleLike()}
          className={`w-fit rounded-full border px-4 py-1.5 text-14-sb transition ${
            post.likedByMe ? "border-error text-error" : "border-gray-300 text-gray-600"
          }`}
        >
          ♥ 좋아요 {post.likeCount}
        </button>
      </article>

      {post.poll && (
        <PollView postId={post.id} poll={post.poll} onChange={(poll) => setPost({ ...post, poll })} />
      )}

      <PostComments
        postId={post.id}
        userId={userId}
        onCountChange={(delta) => setPost((prev) => (prev ? { ...prev, commentCount: prev.commentCount + delta } : prev))}
      />
    </div>
  );
}
