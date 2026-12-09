import { Link } from "react-router";
import type { LoungePost } from "@/api/lounges/types";
import { formatTimeAgo } from "@/shared/utils/formatTimeAgo";

type Props = {
  post: LoungePost;
  rank?: number;
  // 라운지 화면에서 열면 글 상세의 뒤로가기가 이 라운지로 돌아온다
  fromLoungeId?: string;
};

export default function PostCard({ post, rank, fromLoungeId }: Props) {
  return (
    <Link
      to={`/lounges/posts/${post.id}`}
      state={fromLoungeId ? { fromLoungeId } : undefined}
      className="flex gap-3 rounded-[12px] border border-gray-200 bg-white px-5 py-4 hover:border-cyan-400 transition"
    >
      {rank !== undefined && <span className="text-18-b text-cyan-600 w-6 shrink-0">{rank}</span>}
      <div className="flex min-w-0 flex-1 flex-col gap-2">
        <div className="flex flex-wrap gap-1">
          {post.lounges.map((lounge) => (
            <span key={lounge.id} className="rounded-full bg-cyan-100 px-2 py-0.5 text-12-m text-cyan-700">
              #{lounge.name}
            </span>
          ))}
          {post.hasPoll && (
            <span className="rounded-full bg-gray-100 px-2 py-0.5 text-12-m text-gray-600">투표</span>
          )}
        </div>
        <p className="text-16-sb text-gray-900 truncate">{post.title}</p>
        <p className="text-14-r text-gray-600 line-clamp-2 whitespace-pre-line">{post.content}</p>
        <div className="rounded-[8px] bg-gray-50 px-3 py-2 text-12-m text-gray-600 truncate">
          📰 {post.article.title}
        </div>
        <div className="flex items-center gap-3 text-12-m text-gray-500">
          <span>{post.author.nickname}</span>
          <span>{formatTimeAgo(post.createdAt)}</span>
          <span className={post.likedByMe ? "text-error" : ""}>♥ {post.likeCount}</span>
          <span>💬 {post.commentCount}</span>
        </div>
      </div>
    </Link>
  );
}
