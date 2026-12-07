import { useEffect, useRef, useState } from "react";
import { Link } from "react-router";
import { getLoungeHome, getPopularPosts } from "@/api/lounges";
import type { LoungeHome, LoungePost, PopularPeriod } from "@/api/lounges/types";
import AllLoungesPanel from "@/features/lounges/components/AllLoungesPanel";
import LoungeCard from "@/features/lounges/components/LoungeCard";
import PopularPostRow from "@/features/lounges/components/PopularPostRow";
import { loungeVisits } from "@/features/lounges/lib/loungeVisits";
import { useAuthInfo } from "@/features/auth/hooks/useAuthInfo";
import EmptyState from "@/shared/components/EmptyState";
import { toastApiError } from "@/shared/utils/toastApiError";

// 내 라운지 칩은 이 개수까지만 먼저 보여 주고, 나머지는 펼쳐 보기
const MY_LOUNGE_PREVIEW = 8;

const PERIODS: { value: PopularPeriod; label: string }[] = [
  { value: "DAY", label: "하루" },
  { value: "WEEK", label: "일주일" },
  { value: "MONTH", label: "한달" },
];

/* 라운지 홈: 키워드 검색과 전체 라운지 패널, 내 라운지 칩(새 글 빨간 점, 많으면 펼쳐 보기), 요즘 핫한 라운지, 전체 인기 글 */
export default function LoungeHomePage() {
  const { userId } = useAuthInfo();
  const [home, setHome] = useState<LoungeHome>({ myLounges: [], hotLounges: [] });
  const [keyword, setKeyword] = useState("");
  const [panelOpen, setPanelOpen] = useState(false);
  const searchRef = useRef<HTMLDivElement>(null);
  const [period, setPeriod] = useState<PopularPeriod>("WEEK");
  const [popular, setPopular] = useState<LoungePost[]>([]);
  const [showAllMine, setShowAllMine] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    getLoungeHome(controller.signal)
      .then(setHome)
      .catch((error) => {
        if (!controller.signal.aborted) toastApiError(error);
      });
    return () => controller.abort();
  }, [userId]);

  useEffect(() => {
    const controller = new AbortController();
    getPopularPosts(period, controller.signal)
      .then(setPopular)
      .catch((error) => {
        if (!controller.signal.aborted) toastApiError(error);
      });
    return () => controller.abort();
  }, [period, userId]);

  // 전체 라운지 패널: 바깥을 누르거나 ESC면 닫는다
  useEffect(() => {
    if (!panelOpen) return;
    const handleMouseDown = (e: MouseEvent) => {
      if (searchRef.current && e.target instanceof Node && !searchRef.current.contains(e.target)) setPanelOpen(false);
    };
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") setPanelOpen(false);
    };
    document.addEventListener("mousedown", handleMouseDown);
    document.addEventListener("keydown", handleKeyDown);
    return () => {
      document.removeEventListener("mousedown", handleMouseDown);
      document.removeEventListener("keydown", handleKeyDown);
    };
  }, [panelOpen]);

  return (
    <div className="mx-auto flex w-full max-w-[1100px] flex-col gap-8 pb-16">
      <div className="flex flex-col gap-3">
        <h1 className="text-24-b text-gray-900">라운지</h1>
        <p className="text-14-r text-gray-500">키워드 하나마다 열리는 뉴스 광장이에요. 기사를 인용해 이야기를 나눠 보세요.</p>
        <div ref={searchRef} className="relative">
          <input
            value={keyword}
            onChange={(e) => {
              setKeyword(e.target.value);
              setPanelOpen(true);
            }}
            onFocus={() => setPanelOpen(true)}
            onClick={() => setPanelOpen(true)}
            placeholder="🔍 키워드로 라운지 찾기 · 눌러서 전체 라운지 보기"
            aria-expanded={panelOpen}
            className="h-[48px] w-full rounded-[12px] border border-gray-200 bg-white px-4 text-16-r"
          />
          {panelOpen && <AllLoungesPanel keyword={keyword} />}
        </div>
      </div>

      <section className="flex flex-wrap items-center gap-2">
        <span className="mr-1 text-14-sb text-gray-700">내 라운지</span>
        {home.myLounges.length === 0 && (
          <span className="text-14-r text-gray-400">관심사를 구독하면 그 키워드의 라운지가 여기에 모여요.</span>
        )}
        {(showAllMine ? home.myLounges : home.myLounges.slice(0, MY_LOUNGE_PREVIEW)).map((lounge) => (
          <Link
            key={lounge.id}
            to={`/lounges/${lounge.id}`}
            className="relative rounded-full border border-gray-200 bg-white px-3 py-1.5 text-14-m text-gray-800 hover:border-cyan-400"
          >
            #{lounge.name}
            {loungeVisits.hasNewPost(userId, lounge.id, lounge.lastPostAt) && (
              <span aria-label="새 글" className="absolute -right-0.5 -top-0.5 h-2 w-2 rounded-full bg-error" />
            )}
          </Link>
        ))}
        {home.myLounges.length > MY_LOUNGE_PREVIEW && (
          <button
            type="button"
            aria-expanded={showAllMine}
            onClick={() => setShowAllMine((prev) => !prev)}
            className="rounded-full px-3 py-1.5 text-14-m text-cyan-600 hover:bg-cyan-100"
          >
            {showAllMine ? "접기" : `+${home.myLounges.length - MY_LOUNGE_PREVIEW}개 더 보기`}
          </button>
        )}
      </section>

      <div className="flex gap-8">
        <div className="flex flex-1 flex-col gap-8">

          <section className="flex flex-col gap-3">
            <div className="flex items-center justify-between">
              <h2 className="text-18-b text-gray-900">전체 인기 글</h2>
              <div className="flex gap-1">
                {PERIODS.map((p) => (
                  <button
                    key={p.value}
                    type="button"
                    onClick={() => setPeriod(p.value)}
                    className={`rounded-full px-3 py-1 text-14-m ${
                      period === p.value ? "bg-cyan-500 text-white" : "bg-gray-100 text-gray-600"
                    }`}
                  >
                    {p.label}
                  </button>
                ))}
              </div>
            </div>
            {popular.length === 0 ? (
              <EmptyState message="이 기간에 좋아요를 받은 글이 아직 없어요." className="py-10" />
            ) : (
              <div className="flex flex-col rounded-[12px] border border-gray-200 bg-white">
                {popular.map((post, index) => (
                  <PopularPostRow key={post.id} post={post} rank={index + 1} />
                ))}
              </div>
            )}
          </section>
        </div>

        <aside className="flex w-[300px] shrink-0 flex-col gap-3">
          <h2 className="text-18-b text-gray-900">요즘 핫한 라운지</h2>
          {home.hotLounges.map((lounge, index) => (
            <LoungeCard key={lounge.id} lounge={lounge} rank={index + 1} />
          ))}
          {home.hotLounges.length === 0 && <p className="text-14-r text-gray-400">이번 주엔 아직 조용해요.</p>}
        </aside>
      </div>
    </div>
  );
}
