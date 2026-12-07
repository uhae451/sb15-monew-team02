import { Link } from "react-router";
import NotificationButton from "@/shared/components/gnb/NotificationButton";
import LogoutButton from "@/shared/components/gnb/LogoutButton";
import ProfileAvatar from "@/features/user/components/ProfileAvatar";
import { useAuthInfo } from "@/features/auth/hooks/useAuthInfo";
import { ROUTES } from "@/shared/constants/routes";

export default function UserMenu() {
  const { user } = useAuthInfo();

  return (
    <div className="flex items-center justify-between sm:gap-6 gap-3 h-[36px]">
      {/* 프로필 사진 (#86): 누르면 마이페이지로 이동 */}
      <Link to={ROUTES.MYPAGE} aria-label="마이페이지" title="마이페이지">
        <ProfileAvatar src={user?.profileImageUrl} size={32} />
      </Link>
      <NotificationButton />
      <LogoutButton />
    </div>
  );
}
