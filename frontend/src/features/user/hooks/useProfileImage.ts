import { useState } from "react";
import { toast } from "react-toastify";
import { deleteProfileImage, uploadProfileImage } from "@/api/users";
import { useAuth } from "@/features/auth/hooks/useAuth";
import { authSession } from "@/features/auth/utils/authSession";
import { toastApiError } from "@/shared/utils/toastApiError";

const ALLOWED_TYPES = ["image/jpeg", "image/png", "image/webp"];
const MAX_SIZE = 5 * 1024 * 1024; // 5MB (서버 제한과 같음)

/* 프로필 이미지 업로드·삭제 (#86)
 - 서버가 파일 내용(시그니처)까지 다시 검사하지만, 큰 파일을 보내기 전에 형식·크기를 먼저 알려준다.
 - 성공하면 세션의 사용자 정보를 바꿔 프로필 카드와 헤더 사진이 함께 갱신되게 한다.
 */
export function useProfileImage() {
  const user = useAuth();
  const [isUploading, setIsUploading] = useState(false);

  const upload = async (file: File) => {
    if (!user || isUploading) return;
    if (!ALLOWED_TYPES.includes(file.type)) {
      toast.error("JPEG, PNG, WebP 이미지만 올릴 수 있습니다.");
      return;
    }
    if (file.size > MAX_SIZE) {
      toast.error("파일은 5MB 이하만 올릴 수 있습니다.");
      return;
    }

    try {
      setIsUploading(true);
      const updatedUser = await uploadProfileImage(user.id, file);
      authSession.write(updatedUser);
      toast.success("프로필 사진이 변경되었습니다.");
    } catch (error) {
      toastApiError(error);
    } finally {
      setIsUploading(false);
    }
  };

  const remove = async () => {
    if (!user) return;
    try {
      await deleteProfileImage(user.id);
      authSession.write({ ...user, profileImageUrl: null });
      toast.success("프로필 사진이 삭제되었습니다.");
    } catch (error) {
      toastApiError(error);
    }
  };

  return { upload, remove, isUploading };
}
