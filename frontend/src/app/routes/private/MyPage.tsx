import { useSearchParams } from "react-router";
import ProfileCard from "@/features/user/components/ProfileCard";
import MyPageTabs from "@/features/mypage/components/MyPageTabs";
import BookmarkFolderPanel from "@/features/mypage/components/BookmarkFolderPanel";
import SavedArticleList from "@/features/mypage/components/SavedArticleList";
import EmptyState from "@/shared/components/EmptyState";

export default function MyPage() {
  const [sp] = useSearchParams();
  const current = sp.get("tab");

  const tab =
      current === "interests" || current === "account"
          ? current
          : "saved";

  return (
      <div className="flex justify-center gap-10 w-full">
        {/* 왼쪽 프로필 및 기사 보관함 */}
        <div className="flex flex-col gap-4">
          <ProfileCard />
          <BookmarkFolderPanel />
        </div>

        {/* 오른쪽 마이페이지 콘텐츠 */}
        <div className="flex flex-col w-[895px]">
          <MyPageTabs />

          <div className="mt-2 min-h-[600px]">
            {tab === "saved" && (
                <SavedArticleList />
            )}

            {tab === "interests" && (
                <EmptyState message="아직 생성한 관심사가 없습니다." />
            )}

            {tab === "account" && (
                <EmptyState message="계정 정보" />
            )}
          </div>
        </div>
      </div>
  );
}