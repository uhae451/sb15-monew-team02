import { useSearchParams } from "react-router";
import ProfileCard from "@/features/user/components/ProfileCard";
import MyPageTabs from "@/features/mypage/components/MyPageTabs";
import EmptyState from "@/shared/components/EmptyState";
import BookmarkFolderPanel from "@/features/mypage/components/BookmarkFolderPanel";

export default function MyPage() {
  const [sp] = useSearchParams();
  const tab = sp.get("tab") ?? "saved";

  return (
      <div className="flex justify-center gap-10 w-full">
        <div className="flex flex-col gap-4">
          <ProfileCard />
          <BookmarkFolderPanel />
        </div>

        <div className="flex flex-col w-[895px]">
          <MyPageTabs />

          <div className="mt-2 min-h-[600px]">
            {tab === "saved" && (
                <EmptyState message="아직 저장한 기사가 없습니다." />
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