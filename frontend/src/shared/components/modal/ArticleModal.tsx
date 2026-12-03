import { useEffect, useState } from "react";
import ModalLayout from "@/shared/components/modal/ModalLayout";
import DatePicker from "@/shared/components/DatePicker";
import Button from "@/shared/components/button/Button";
import type { RestoreArticlesParams } from "@/api/articles/types";

interface ArticleModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSave: (data: RestoreArticlesParams) => void;
}

export default function ArticleModal({
  isOpen,
  onClose,
  onSave,
}: ArticleModalProps) {
  const [fromDate, setFromDate] = useState("");
  const [toDate, setToDate] = useState("");

  const isFormValid = fromDate.trim() !== "" && toDate.trim() !== "";

  useEffect(() => {
    if (!isOpen) {
      setFromDate("");
      setToDate("");
    }
  }, [isOpen]);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();

    if (isFormValid) {
      onSave({
        from: fromDate,
        to: toDate,
      });
      onClose();
    }
  };

  return (
    <ModalLayout isOpen={isOpen} onClose={onClose}>
      <form onSubmit={handleSubmit} className="w-[438px] h-auto gap-10">
        <h2 className="text-24-sb mb-10">기사 복구하기</h2>
        <div className="pl-1 text-16-m text-gray-600">날짜</div>
        <DatePicker
          value={fromDate}
          placeholder="시작 날짜"
          onChange={setFromDate}
          className="mb-2"
          label="부터"
          fixedPopover
        />
        <DatePicker
          value={toDate}
          placeholder="종료 날짜"
          onChange={setToDate}
          className="mb-12"
          label="까지"
          fixedPopover
        />

        <Button className="w-full" disabled={!isFormValid} type="submit">
          복구하기
        </Button>
      </form>
    </ModalLayout>
  );
}
