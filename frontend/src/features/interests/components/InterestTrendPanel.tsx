import { useCallback, useEffect, useState } from "react";
import chevronDownIcon from "@/assets/icons/chevron-down-16.svg";
import { getInterestTrends } from "@/api/interests";
import type {
  InterestTrendGroup,
  InterestTrendItem,
  InterestTrendResponse,
  InterestTrendUnit,
} from "@/api/interests/types";
import Skeleton from "@/shared/components/Skeleton";
import InterestTrendChart from "@/features/interests/components/InterestTrendChart";
import { TREND_COLORS } from "@/features/interests/lib/trendColors";

interface InterestTrendPanelProps {
  /* 구독·구독 취소 등으로 값이 바뀌면, 펼쳐진 상태일 때 트렌드를 다시 조회 */
  refreshKey: number;
}

const GROUPS: { value: InterestTrendGroup; label: string }[] = [
  { value: "TOP", label: "상승률 상위" },
  { value: "BOTTOM", label: "상승률 하위" },
];

const UNIT_OPTIONS: { value: InterestTrendUnit; label: string }[] = [
  { value: "1d", label: "1일" },
  { value: "7d", label: "7일" },
];

function TrendIcon() {
  return (
    <svg
      width="20"
      height="20"
      viewBox="0 0 20 20"
      fill="none"
      aria-hidden="true"
    >
      <path
        d="M3 3v14h14"
        stroke="#00bcd4"
        strokeWidth="1.6"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <path
        d="M6 12.5l3-3.5 2.5 2.5L16 6.5"
        stroke="#00bcd4"
        strokeWidth="1.6"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}

/* 상승률 표시: 증가 ▲ 빨강, 감소 ▼ 파랑, 기준일 0명이면 "-" */
function ChangeRate({ item }: { item: InterestTrendItem }) {
  if (item.changeRate === null) {
    return <span className="text-12-m text-gray-400">-</span>;
  }
  const rising = item.changeRate >= 0;
  return (
    <span
      className={`flex items-center gap-1 text-12-m ${
        rising ? "text-red-500" : "text-blue-500"
      }`}
    >
      {rising ? "▲" : "▼"} {Math.abs(item.changeRate).toFixed(1)}%
      {item.previousEstimated && (
        <span className="rounded px-1 text-[10px] leading-4 bg-gray-100 text-gray-500">
          추정
        </span>
      )}
    </span>
  );
}

/* 관심사 목록 위 "모뉴 트렌드" 바. 누르면 같은 자리에서 아래로 펼쳐져 관심사별 구독자 추이를 보여준다 */
export default function InterestTrendPanel({
  refreshKey,
}: InterestTrendPanelProps) {
  const [isOpen, setIsOpen] = useState(false);
  const [unit, setUnit] = useState<InterestTrendUnit>("1d");
  const [trend, setTrend] = useState<InterestTrendResponse | null>(null);
  const [isLoading, setIsLoading] = useState(false);
  const [hasError, setHasError] = useState(false);

  const fetchTrend = useCallback(
    async (signal?: AbortSignal) => {
      setIsLoading(true);
      setHasError(false);
      try {
        setTrend(await getInterestTrends(unit, signal));
      } catch (error) {
        if (signal?.aborted) return;
        console.error("관심사 트렌드 조회 에러:", error);
        setHasError(true);
      } finally {
        if (!signal?.aborted) setIsLoading(false);
      }
    },
    [unit],
  );

  useEffect(() => {
    if (!isOpen) return;
    const controller = new AbortController();
    fetchTrend(controller.signal);
    return () => controller.abort();
  }, [isOpen, fetchTrend, refreshKey]);

  const hasEstimated =
    trend?.interests.some((item) => item.points.some((p) => p.estimated)) ??
    false;

  return (
    <section
      className={`mt-4 border border-cyan-300 rounded-lg bg-white ${
        isOpen ? "px-3 pb-6" : "px-3"
      }`}
    >
      <button
        type="button"
        onClick={() => setIsOpen((prev) => !prev)}
        aria-expanded={isOpen}
        aria-controls="interest-trend-content"
        className={`w-full h-11 flex items-center justify-between cursor-pointer ${
          isOpen ? "border-b border-gray-800" : ""
        }`}
      >
        <span className="flex items-center gap-2 text-14-sb text-gray-900">
          <TrendIcon />
          모뉴 트렌드
        </span>
        <span className="flex items-center gap-1 text-12-m text-cyan-500">
          트렌드 분석하기
          <img
            src={chevronDownIcon}
            alt=""
            className={`w-4 h-4 transition-transform ${isOpen ? "rotate-180" : ""}`}
          />
        </span>
      </button>

      {isOpen && (
        <div id="interest-trend-content" className="pt-4">
          <div className="flex items-start justify-between">
            <div className="text-left">
              <h2 className="text-20-b text-gray-900">관심사 트렌드</h2>
              <p className="mt-1 text-12-m text-gray-400">관심사별 구독자 수</p>
            </div>
            <div
              className="flex items-center gap-2"
              role="group"
              aria-label="조회 단위"
            >
              {UNIT_OPTIONS.map((option) => (
                <button
                  key={option.value}
                  type="button"
                  onClick={() => setUnit(option.value)}
                  aria-pressed={unit === option.value}
                  className={`px-3 py-0.5 rounded-full text-12-m cursor-pointer ${
                    unit === option.value
                      ? "bg-gray-400 text-white"
                      : "text-gray-500 hover:bg-gray-100"
                  }`}
                >
                  {option.label}
                </button>
              ))}
            </div>
          </div>

          {isLoading && !trend ? (
            <Skeleton className="mt-6" height="360px" rounded="rounded-xl" />
          ) : hasError ? (
            <div className="flex flex-col items-center justify-center gap-3 min-h-[200px]">
              <p className="text-14-m text-gray-500">
                트렌드를 불러오지 못했습니다.
              </p>
              <button
                type="button"
                onClick={() => fetchTrend()}
                className="px-3 py-1 rounded-md border border-gray-300 text-12-m text-gray-600 cursor-pointer"
              >
                다시 시도
              </button>
            </div>
          ) : !trend || trend.interests.length === 0 ? (
            <div className="flex items-center justify-center min-h-[200px]">
              <p className="text-14-m text-gray-400">
                아직 구독 데이터가 없습니다.
              </p>
            </div>
          ) : (
            <div
              className={`mt-6 mx-auto max-w-[760px] ${isLoading ? "opacity-60" : ""}`}
            >
              <h3 className="text-16-b text-gray-900 text-left">
                오늘의 관심사 변동
              </h3>
              <div className="mt-3 grid grid-cols-2 divide-x divide-gray-200">
                {GROUPS.map((group) => {
                  const items = trend.interests.filter(
                    (item) => item.group === group.value,
                  );
                  return (
                    <div
                      key={group.value}
                      className={group.value === "TOP" ? "pr-4" : "pl-4"}
                    >
                      <p className="text-12-m text-gray-400 text-left">
                        {group.label}
                      </p>
                      {items.length === 0 ? (
                        <p className="mt-1 text-14-m text-gray-300 text-left">
                          -
                        </p>
                      ) : (
                        <ol className="mt-1 grid grid-cols-2 gap-4">
                          {items.map((item) => (
                            <li
                              key={item.interestId}
                              className="flex items-center gap-2 min-w-0"
                            >
                              <span className="text-14-m text-gray-400">
                                {item.rank}
                              </span>
                              <span
                                className="text-14-b text-gray-900 truncate"
                                title={item.name}
                              >
                                {item.name}
                              </span>
                              <ChangeRate item={item} />
                            </li>
                          ))}
                        </ol>
                      )}
                    </div>
                  );
                })}
              </div>
              <p className="mt-2 text-12-m text-gray-600 text-left">
                {unit === "1d" ? "전일" : "7일 전"} 대비 구독자 증가율
              </p>

              <div className="mt-4">
                <InterestTrendChart
                  dates={trend.dates}
                  interests={trend.interests}
                />
              </div>

              <ul className="mt-2 flex items-center gap-4">
                {trend.interests.map((item, index) => (
                  <li
                    key={item.interestId}
                    className="flex items-center gap-1.5 text-12-m text-gray-700"
                  >
                    <span
                      className="w-2.5 h-2.5 rounded-full"
                      style={{
                        backgroundColor:
                          TREND_COLORS[index % TREND_COLORS.length],
                      }}
                    />
                    {item.name}
                  </li>
                ))}
              </ul>
              {hasEstimated && (
                <p className="mt-2 text-12-r text-gray-400 text-left">
                  점선은 현재 구독 기준 추정값입니다 (구독 취소 이력 미반영)
                </p>
              )}
            </div>
          )}
        </div>
      )}
    </section>
  );
}
