import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router";
import { deletePost, getPost, likePost, unlikePost } from "@/api/lounges";
import type { LoungePost } from "@/api/lounges/types";
import PollView from "@/features/lounges/components/PollView";
import PostComments from "@/features/lounges/components/PostComments";
import { useAuthInfo } from "@/features/auth/hooks/useAuthInfo";
import { formatTimeAgo } from "@/shared/utils/formatTimeAgo";
import { toastApiError } from "@/shared/utils/toastApiError";

/* 글 상세: 게시된 라운지, 인용 기사, 투표, 좋아요, 댓글·답글 */
export default function LoungePostPage() {
  const { postId = "" } = useParams();
  const { userId } = useAuthInfo();
  const navigate = useNavigate();
  const [post, setPost] = useState<LoungePost | null>(null);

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

  const toggleLike = async () => {
    try {
      const result = post.likedByMe ? await unlikePost(post.id) : await likePost(post.id);
      setPost({ ...post, likeCount: result.likeCount, likedByMe: result.likedByMe });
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
        <h1 className="text-24-b text-gray-900">{post.title}</h1>
        <div className="flex items-center gap-3 text-14-m text-gray-500">
          <span className="text-gray-800">{post.author.nickname}</span>
          <span>{formatTimeAgo(post.createdAt)}</span>
          {post.author.id === userId && (
            <button type="button" className="ml-auto text-12-m text-gray-500 hover:text-error" onClick={() => void remove()}>
              삭제
            </button>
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
        <p className="text-16-r text-gray-800 whitespace-pre-line">{post.content}</p>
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
