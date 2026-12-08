import type { RecommendedInterestItem } from "@/api/interests/types";
import Skeleton from "@/shared/components/Skeleton";

interface RecommendedInterestCardProps {
  recommendation: RecommendedInterestItem | null;
  isLoading: boolean;
  isAccepting: boolean;
  onAccept: (item: RecommendedInterestItem) => void;
  onSkip: () => void;
}

/* 관심사 페이지 왼쪽 사이드바: 온톨로지 기반 추천 관심사 1건을 컴팩트하게 표시 */
export default function RecommendedInterestCard({
  recommendation,
  isLoading,
  isAccepting,
  onAccept,
  onSkip,
}: RecommendedInterestCardProps) {
  return (
    <div>
      <h2
        id="recommended-interest-heading"
        className="px-1 mb-2 text-14-b text-gray-800"
      >
        이런 관심사는 어떠세요?
      </h2>

      {isLoading ? (
        <Skeleton className="w-full h-[144px] rounded-2xl" />
      ) : !recommendation ? (
        <div className="w-full min-h-[120px] border border-gray-200 rounded-2xl p-4 bg-white flex items-center justify-center text-center">
          <p className="text-12-m text-gray-400 leading-5">
            추천할 수 있는 관심사를
            <br />
            모두 구독 중이에요.
          </p>
        </div>
      ) : (
        <div className="w-full min-h-[144px] border border-gray-200 rounded-2xl p-4 bg-white flex flex-col justify-between gap-3">
          <div className="min-w-0">
            <div className="flex items-center justify-between gap-1.5">
              <h3
                className="text-16-b text-gray-900 truncate"
                title={recommendation.name}
              >
                {recommendation.name}
              </h3>
              <span
                className={
                  recommendation.existsInDb
                    ? "shrink-0 rounded-md px-1.5 py-0.5 text-12-m bg-cyan-100 text-cyan-600"
                    : "shrink-0 rounded-md px-1.5 py-0.5 text-12-m bg-gray-100 text-gray-500"
                }
              >
                {recommendation.existsInDb ? "구독" : "추가"}
              </span>
            </div>

            <p
              className="mt-2 text-12-m text-gray-500 line-clamp-2 break-keep"
              title={recommendation.suggestedKeywords.join(", ")}
            >
              {recommendation.suggestedKeywords.join(", ")}
            </p>
          </div>

          <div className="flex items-center justify-end gap-2">
            <button
              type="button"
              disabled={isAccepting}
              onClick={() => onAccept(recommendation)}
              title={
                recommendation.existsInDb
                  ? "이 관심사 구독하기"
                  : "새 관심사로 추가하고 구독하기"
              }
              aria-label={
                recommendation.existsInDb
                  ? `${recommendation.name} 구독하기`
                  : `${recommendation.name} 추가 및 구독하기`
              }
              className="w-8 h-8 rounded-lg border-2 border-cyan-500 bg-white text-cyan-500 hover:bg-cyan-500 hover:text-white flex items-center justify-center transition cursor-pointer disabled:opacity-50 disabled:cursor-not-allowed"
            >
              <svg
                width="16"
                height="16"
                viewBox="0 0 16 16"
                fill="none"
                aria-hidden="true"
              >
                <path
                  d="M3 8.5L6.5 12L13 4.5"
                  stroke="currentColor"
                  strokeWidth="2.2"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                />
              </svg>
            </button>

            <button
              type="button"
              disabled={isAccepting}
              onClick={onSkip}
              title="다른 관심사 추천받기"
              aria-label="다른 관심사 추천받기"
              className="w-8 h-8 rounded-lg border-2 border-error bg-white text-error hover:bg-error hover:text-white flex items-center justify-center transition cursor-pointer disabled:opacity-50 disabled:cursor-not-allowed"
            >
              <svg
                width="14"
                height="14"
                viewBox="0 0 14 14"
                fill="none"
                aria-hidden="true"
              >
                <path
                  d="M3 3L11 11M11 3L3 11"
                  stroke="currentColor"
                  strokeWidth="2.2"
                  strokeLinecap="round"
                />
              </svg>
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
