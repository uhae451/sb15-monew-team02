import checkIcon from "@/assets/icons/check-default.svg";
import type { InterestId } from "@/types/ids";

interface SubscribedInterestCardProps {
  interestId: InterestId;
  name: string;
  creatorNickname: string | null;
  onUnsubscribeClick: (id: InterestId) => void;
}

/* 관심사 페이지 사이드바의 구독 중인 관심사 카드: 이름 · 등록자 · 구독 취소 버튼을 한 줄로 표시 */
export default function SubscribedInterestCard({
  interestId,
  name,
  creatorNickname,
  onUnsubscribeClick,
}: SubscribedInterestCardProps) {
  return (
    <div className="w-full h-[50px] border border-gray-200 rounded-xl pl-3 pr-3 bg-white flex items-center justify-between gap-2">
      <div className="flex items-baseline gap-1.5 min-w-0">
        <h3
          className="text-16-b text-gray-900 shrink-0 max-w-[96px] truncate"
          title={name}
        >
          {name}
        </h3>
        {creatorNickname && (
          <span
            className="text-14-r text-gray-500 truncate"
            title={`${creatorNickname}(생성자)`}
          >
            {creatorNickname}(생성자)
          </span>
        )}
      </div>
      {/* 공용 Button의 sm(40px)보다 작은 크기라 secondary 스타일을 직접 적용 */}
      <button
        type="button"
        className="shrink-0 h-[26px] px-1.5 inline-flex items-center gap-0.5 rounded-md border border-cyan-500 bg-white text-14-sb text-cyan-500 hover:border-cyan-600 hover:text-cyan-600 transition"
        onClick={() => onUnsubscribeClick(interestId)}
      >
        <img src={checkIcon} className="w-4 h-4" alt="" aria-hidden="true" />
        구독 중
      </button>
    </div>
  );
}
