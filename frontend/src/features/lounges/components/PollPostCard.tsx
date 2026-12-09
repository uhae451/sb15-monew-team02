import { Link } from "react-router";
import type { LoungePost } from "@/api/lounges/types";
import { formatTimeAgo } from "@/shared/utils/formatTimeAgo";

// fromLoungeId: 라운지 화면에서 열면 글 상세의 뒤로가기가 이 라운지로 돌아온다
type Props = { post: LoungePost; fromLoungeId?: string };

/* 투표 탭의 카드: 질문, 진행 중/마감, 참여 수, 의견 갈림 */
export default function PollPostCard({ post, fromLoungeId }: Props) {
  const poll = post.poll;
  if (!poll) return null;
  const leader = [...poll.options].sort((a, b) => b.voteCount - a.voteCount)[0];
  return (
    <Link
      to={`/lounges/posts/${post.id}`}
      state={fromLoungeId ? { fromLoungeId } : undefined}
      className={`flex flex-col gap-2 rounded-[12px] border bg-white px-5 py-4 transition hover:border-cyan-400 ${
        poll.closed ? "border-gray-200 opacity-80" : "border-cyan-200"
      }`}
    >
      <div className="flex flex-wrap items-center gap-2">
        <span
          className={`rounded-full px-2 py-0.5 text-12-sb ${
            poll.closed ? "bg-gray-100 text-gray-500" : "bg-cyan-500 text-white"
          }`}
        >
          {poll.closed ? "마감" : "진행 중"}
        </span>
        {poll.split && poll.totalVotes > 0 && (
          <span className="rounded-full bg-orange/10 px-2 py-0.5 text-12-sb text-orange">의견 갈림</span>
        )}
        {poll.myOptionId && <span className="text-12-m text-cyan-600">투표함</span>}
      </div>
      <p className="text-16-sb text-gray-900">🗳 {poll.question}</p>
      <p className="text-14-r text-gray-600 truncate">{post.title}</p>
      {poll.totalVotes > 0 && leader && (
        <p className="text-12-m text-gray-600">
          {poll.closed ? "결과" : "현재 1위"}: {leader.content} ({leader.percent}%)
        </p>
      )}
      <div className="flex items-center gap-3 text-12-m text-gray-500">
        <span>{post.author.nickname}</span>
        <span>{formatTimeAgo(post.createdAt)}</span>
        <span>{poll.totalVotes}명 참여</span>
        {!poll.closed && <span>{new Date(poll.endsAt).toLocaleString("ko-KR")} 마감</span>}
      </div>
    </Link>
  );
}
