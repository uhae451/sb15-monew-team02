import { Link } from "react-router";
import type { HotLounge } from "@/api/lounges/types";

type Props = {
  lounge: HotLounge;
  rank: number;
};

/* 요즘 핫한 라운지 카드: 순위, 이름, 이번 주 활동 */
export default function LoungeCard({ lounge, rank }: Props) {
  return (
    <Link
      to={`/lounges/${lounge.id}`}
      className="flex items-center gap-3 rounded-[12px] border border-gray-200 bg-white px-4 py-3 hover:border-cyan-400 transition"
    >
      <span className="w-4 shrink-0 text-16-b text-cyan-600">{rank}</span>
      <div className="flex min-w-0 flex-col gap-0.5">
        <span className="truncate text-16-sb text-gray-900">#{lounge.name}</span>
        <span className="text-12-m text-gray-500">
          이번 주 글 {lounge.weeklyPostCount} · 댓글 {lounge.weeklyCommentCount} · 좋아요 {lounge.weeklyLikeCount}
        </span>
      </div>
    </Link>
  );
}
