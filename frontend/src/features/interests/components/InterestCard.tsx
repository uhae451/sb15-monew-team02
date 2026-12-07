import kebabMenuIcon from "@/assets/icons/kebab-menu-32.svg";
import personIcon from "@/assets/icons/person.svg";
import checkIcon from "@/assets/icons/check-default.svg";
import Button from "@/shared/components/button/Button";
import { useState } from "react";
import type { InterestId } from "@/types/ids";
import InterestDetailModal from "@/features/interests/components/InterestDetailModal";
import InterestEditModal from "@/shared/components/modal/InterestEditModal";
import useInterestEditModal from "@/shared/hooks/useInterestEditModal";

interface InterestCardProps {
  interestId: InterestId;
  name: string;
  keywords: string[];
  subscriberCount: number;
  isSubscribed?: boolean;
  onSubscribeClick: (id: InterestId, isSubscribed: boolean) => void;
  onSaveKeyword: (id: InterestId, keywords: string[]) => void;
}

export default function InterestCard({
  interestId,
  name,
  keywords,
  subscriberCount,
  isSubscribed = false,
  onSubscribeClick,
  onSaveKeyword,
}: InterestCardProps) {
  const [isDetailOpen, setIsDetailOpen] = useState(false);
  const {
    isOpen: isEditOpen,
    openModal: openEditModal,
    onClose: closeEditModal,
    initialData: editInitialData,
  } = useInterestEditModal();

  // 모달 바깥 클릭 시 닫히는 구조라 겹쳐 띄우지 않고, 상세 모달을 닫은 뒤 수정 모달을 연다
  const handleEditKeywords = (currentKeywords: string[]) => {
    setIsDetailOpen(false);
    openEditModal({ keywords: currentKeywords });
  };

  const handleSubscribeClick = () => {
    onSubscribeClick(interestId, isSubscribed);
  };

  return (
    <div className="w-full h-[232px] border border-gray-200 rounded-2xl p-6 bg-white flex flex-col">
      <div className="flex justify-between items-center mb-4">
        <h2 className="text-20-b text-gray-900">{name}</h2>
        <button
          onClick={() => setIsDetailOpen(true)}
          aria-label="관심사 상세 정보 보기"
        >
          <img src={kebabMenuIcon} className="w-8 h-8" alt="상세 정보" />
        </button>
      </div>

      <div className="flex flex-wrap gap-2 mb-6 flex-1 overflow-y-auto">
        {keywords.map((keyword, index) => (
          <div
            key={index}
            className="rounded-lg py-1 px-2 bg-gray-100 text-16-m text-gray-500 h-fit"
          >
            {keyword}
          </div>
        ))}
      </div>

      <div className="flex justify-between items-center">
        <div className="flex items-center justify-center">
          <img src={personIcon} className="w-6 h-6" alt="사람모양" />
          <span className="text-14-r text-gray-500">
            {subscriberCount} 구독자
          </span>
        </div>
        {isSubscribed ? (
          <Button
            variant="secondary"
            size="sm"
            className="flex gap-1 min-w-[91px]"
            onClick={handleSubscribeClick}
          >
            <img src={checkIcon} className="w-4 h-4" alt="체크" />
            구독 중
          </Button>
        ) : (
          <Button
            className="min-w-[91px]"
            size="sm"
            onClick={handleSubscribeClick}
          >
            구독하기
          </Button>
        )}
      </div>
      <InterestDetailModal
        isOpen={isDetailOpen}
        onClose={() => setIsDetailOpen(false)}
        interestId={interestId}
        onEditKeywords={handleEditKeywords}
      />
      <InterestEditModal
        isOpen={isEditOpen}
        onClose={closeEditModal}
        onSave={(updatedKeywords) => onSaveKeyword(interestId, updatedKeywords)}
        initialData={editInitialData}
      />
    </div>
  );
}
