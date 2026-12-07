import { useEffect, useState } from "react";
import ModalLayout from "@/shared/components/modal/ModalLayout";
import Button from "@/shared/components/button/Button";
import { getInterestDetail } from "@/api/interests";
import type { InterestDetail } from "@/api/interests/types";
import type { InterestId } from "@/types/ids";

interface InterestDetailModalProps {
  isOpen: boolean;
  onClose: () => void;
  interestId: InterestId;
  onEditKeywords: (keywords: string[]) => void;
}

export default function InterestDetailModal({
  isOpen,
  onClose,
  interestId,
  onEditKeywords,
}: InterestDetailModalProps) {
  const [detail, setDetail] = useState<InterestDetail | null>(null);
  const [isError, setIsError] = useState(false);

  // 모달이 열릴 때마다 최신 상세 정보를 조회 (닫히면 요청 취소)
  useEffect(() => {
    if (!isOpen) return;

    const controller = new AbortController();
    setDetail(null);
    setIsError(false);

    getInterestDetail(interestId, controller.signal)
      .then(setDetail)
      .catch((error) => {
        if (controller.signal.aborted) return;
        console.error(error);
        setIsError(true);
      });

    return () => controller.abort();
  }, [isOpen, interestId]);

  return (
    <ModalLayout isOpen={isOpen} onClose={onClose}>
      <h2 className="text-20-b text-gray-900 mb-6">관심사 상세 정보</h2>

      {isError ? (
        <p className="text-16-m text-gray-500">
          관심사 정보를 불러오지 못했습니다.
        </p>
      ) : !detail ? (
        <p className="text-16-m text-gray-500">불러오는 중...</p>
      ) : (
        <dl className="flex flex-col gap-5">
          <div>
            <dt className="text-14-m text-gray-500 mb-1">관심사 이름</dt>
            <dd className="text-18-sb text-gray-900">{detail.name}</dd>
          </div>
          <div>
            <dt className="text-14-m text-gray-500 mb-1">만든 사용자</dt>
            <dd className="text-16-m text-gray-900">
              {detail.creatorNickname ?? "알 수 없음"}
            </dd>
          </div>
          <div>
            <dt className="text-14-m text-gray-500 mb-2">키워드</dt>
            <dd className="flex flex-wrap gap-2">
              {detail.keywords.map((keyword) => (
                <span
                  key={keyword}
                  className="rounded-lg py-1 px-2 bg-gray-100 text-16-m text-gray-500"
                >
                  {keyword}
                </span>
              ))}
            </dd>
          </div>
          {detail.modifiableByMe && (
            <Button
              className="w-full mt-2"
              onClick={() => onEditKeywords(detail.keywords)}
            >
              키워드 수정
            </Button>
          )}
        </dl>
      )}
    </ModalLayout>
  );
}
