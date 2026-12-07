import { useState } from "react";
import userIconUrl from "@/assets/icons/user.svg";

interface ProfileAvatarProps {
  src?: string | null;
  size?: number;
  className?: string;
}

/* 동그란 프로필 사진 (#86)
 - src가 없거나 불러오기에 실패하면 기본 사람 아이콘을 보여준다.
 - 실패한 주소를 기억해 두고, 새 사진으로 src가 바뀌면 다시 불러온다.
 */
export default function ProfileAvatar({
  src,
  size = 40,
  className = "",
}: ProfileAvatarProps) {
  const [failedSrc, setFailedSrc] = useState<string | null>(null);

  return (
    <span
      className={`inline-flex shrink-0 items-center justify-center overflow-hidden rounded-full bg-gray-100 ${className}`}
      style={{ width: size, height: size }}
    >
      {src && failedSrc !== src ? (
        <img
          src={src}
          alt="프로필 사진"
          className="h-full w-full object-cover"
          onError={() => setFailedSrc(src)}
        />
      ) : (
        <img src={userIconUrl} alt="" className="h-3/4 w-3/4" />
      )}
    </span>
  );
}
