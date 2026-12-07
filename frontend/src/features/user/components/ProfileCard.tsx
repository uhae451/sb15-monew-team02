import { useRef } from "react";
import type { ChangeEvent } from "react";
import { useAuthInfo } from "@/features/auth/hooks/useAuthInfo";
import EditProfileButton from "./EditNicknameButton";
import ProfileAvatar from "./ProfileAvatar";
import { useProfileImage } from "@/features/user/hooks/useProfileImage";
import ConfirmModal from "@/shared/components/modal/ConfirmModal";
import useConfirmModal from "@/shared/hooks/useConfirmModal";

export default function ProfileCard() {
  const { userName, userEmail, user } = useAuthInfo();
  const { upload, remove, isUploading } = useProfileImage();
  const fileInputRef = useRef<HTMLInputElement>(null);
  const {
    isOpen: isConfirmOpen,
    openModal: openConfirmModal,
    onClose: closeConfirmModal,
    initialData: confirmModalData,
  } = useConfirmModal();

  const imageUrl = user?.profileImageUrl ?? null;

  const openFilePicker = () => fileInputRef.current?.click();

  const handleFileChange = (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = ""; // 같은 파일을 다시 골라도 change가 일어나게 비운다
    if (file) void upload(file);
  };

  const handleRemoveClick = () => {
    openConfirmModal({
      title: "프로필 사진 삭제",
      message: "프로필 사진을 삭제하시겠습니까?",
      confirmText: "삭제",
      cancelText: "취소",
      onConfirm: remove,
    });
  };

  return (
    <div className="flex flex-col gap-4 w-[260px] bg-white rounded-2xl border border-gray-200 p-6">
      <div className="flex items-center gap-4">
        <button
          type="button"
          onClick={openFilePicker}
          disabled={isUploading}
          aria-label="프로필 사진 변경"
          title="프로필 사진 변경"
          className="shrink-0 rounded-full disabled:opacity-50"
        >
          <ProfileAvatar src={imageUrl} size={56} />
        </button>
        <div className="flex flex-col min-w-0">
          <div className="flex items-center gap-1.5">
            <p className="text-black text-18-sb truncate">{userName}</p>
            <EditProfileButton />
          </div>
          <span className="text-[#9EA5B0] text-16-r truncate">{userEmail}</span>
        </div>
      </div>

      <div className="flex gap-3 text-14-m">
        <button
          type="button"
          onClick={openFilePicker}
          disabled={isUploading}
          className="text-gray-600 hover:text-gray-900 disabled:text-gray-300"
        >
          {isUploading ? "올리는 중..." : "사진 변경"}
        </button>
        {imageUrl && (
          <button
            type="button"
            onClick={handleRemoveClick}
            disabled={isUploading}
            className="text-gray-400 hover:text-gray-600 disabled:text-gray-300"
          >
            사진 삭제
          </button>
        )}
      </div>

      <input
        ref={fileInputRef}
        type="file"
        accept="image/jpeg,image/png,image/webp"
        className="hidden"
        onChange={handleFileChange}
      />

      {confirmModalData && (
        <ConfirmModal
          isOpen={isConfirmOpen}
          onClose={closeConfirmModal}
          onConfirm={confirmModalData.onConfirm}
          title={confirmModalData.title}
          message={confirmModalData.message}
          confirmText={confirmModalData.confirmText}
          cancelText={confirmModalData.cancelText}
        />
      )}
    </div>
  );
}
