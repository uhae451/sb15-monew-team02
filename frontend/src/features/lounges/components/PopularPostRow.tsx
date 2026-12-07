import { Link } from "react-router";
import type { LoungePost } from "@/api/lounges/types";

type Props = {
  post: LoungePost;
  rank: number;
};

/* 전체 인기 글 한 줄: 순위 · 라운지 · 제목 · 좋아요/댓글, 아래에 인용 기사 */
export default function PopularPostRow({ post, rank }: Props) {
  return (
    <Link
      to={`/lounges/posts/${post.id}`}
      className="flex items-center gap-3 border-b border-gray-100 px-4 py-3 last:border-b-0 hover:bg-gray-50"
    >
      <span className="w-5 shrink-0 text-16-b text-cyan-600">{rank}</span>
      <div className="flex min-w-0 flex-1 flex-col gap-1">
        <div className="flex min-w-0 items-center gap-2">
          {post.lounges.map((lounge) => (
            <span key={lounge.id} className="shrink-0 rounded-full bg-cyan-100 px-2 py-0.5 text-12-m text-cyan-700">
              #{lounge.name}
            </span>
          ))}
          {post.hasPoll && (
            <span className="shrink-0 rounded-full bg-gray-100 px-2 py-0.5 text-12-m text-gray-600">투표</span>
          )}
          <span className="truncate text-16-sb text-gray-900">{post.title}</span>
        </div>
        <span className="truncate text-12-m text-gray-500">📰 {post.article.title}</span>
      </div>
      <div className="flex shrink-0 items-center gap-3 text-12-m text-gray-500">
        <span className={post.likedByMe ? "text-error" : ""}>♥ {post.likeCount}</span>
        <span>💬 {post.commentCount}</span>
      </div>
    </Link>
  );
}
