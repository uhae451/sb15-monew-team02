import { useState } from "react";
import { useSearchParams } from "react-router";
import ProfileCard from "@/features/user/components/ProfileCard";
import MyPageTabs from "@/features/mypage/components/MyPageTabs";
import BookmarkFolderPanel from "@/features/mypage/components/BookmarkFolderPanel";
import SavedArticleList from "@/features/mypage/components/SavedArticleList";
import ArticleMemoList from "@/features/mypage/components/ArticleMemoList";
import EmptyState from "@/shared/components/EmptyState";

export default function MyPage() {
  const [sp] = useSearchParams();
  const current = sp.get("tab");

  const [selectedFolder, setSelectedFolder] = useState("all");

  const [dragOverFolder, setDragOverFolder] =
      useState<string | null>(null);

  const tab =
      current === "interests" || current === "memos"
          ? current
          : "saved";

  return (
      <div
          className="flex justify-center gap-10 w-full"
          onDragEnd={() => setDragOverFolder(null)}
      >
        {/* 왼쪽 프로필 및 기사 보관함 */}
        <div className="flex flex-col gap-4">
          <ProfileCard />

          {tab === "saved" && (
              <BookmarkFolderPanel
                  selectedFolder={selectedFolder}
                  onSelectFolder={setSelectedFolder}
                  dragOverFolder={dragOverFolder}
                  onDragOverFolder={setDragOverFolder}
              />
          )}
        </div>

        {/* 오른쪽 마이페이지 콘텐츠 */}
        <div className="flex flex-col w-[895px]">
          <MyPageTabs />

          <div className="mt-2 min-h-[600px]">

            {/* 저장한 기사 */}
            {tab === "saved" && (
                <SavedArticleList
                    selectedFolder={selectedFolder}
                />
            )}

            {/* 내가 만든 관심사 */}
            {tab === "interests" && (
                <EmptyState
                    message="아직 생성한 관심사가 없습니다."
                />
            )}

            {/* 메모 모아보기 */}
            {tab === "memos" && (
                <ArticleMemoList />
            )}

          </div>
        </div>
      </div>
  );
}