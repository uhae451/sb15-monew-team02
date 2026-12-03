import { useMemo, useRef, useState } from "react";
import leadBellIconUrl from "@/assets/icons/notification-default.svg";
import unleadBellIconUrl from "@/assets/icons/notification-unread.svg";
import NotificationsPanel from "@/features/notifications/components/NotificationsPanel";
import { useNotifications } from "@/features/notifications/hooks/useNotifications";
import { useAuthInfo } from "@/features/auth/hooks/useAuthInfo";
import type { UserId } from "@/types/ids";
import { useClosePopup } from "@/shared/hooks/useClosePopup";
import useArticleDetailModal from "@/shared/hooks/useArticleDetailModal";
import ArticleDetailModal from "@/shared/components/modal/ArticleDetailModal";

type NotificationButtonProps = {
  pageSize?: number; // 기본 50
  className?: string;
};

export default function NotificationButton({
  pageSize = 20,
  className,
}: NotificationButtonProps) {
  const { userId } = useAuthInfo();
  const uid = userId! as UserId;

  const { items, total, refresh } = useNotifications({ userId: uid, pageSize });
  // 읽은 알림도 목록에 남으므로 안읽은 알림 수(total)로 판단한다.
  const hasUnread = useMemo(
    () => total > 0 || items.some((n) => !n.confirmed),
    [items, total],
  );
  const iconSrc = hasUnread ? unleadBellIconUrl : leadBellIconUrl;
  const ariaLabel = hasUnread ? "읽지 않은 알림 있음" : "읽지 않은 알림 없음";

  const [isOpen, setIsOpen] = useState(false);
  const panelRef = useRef<HTMLDivElement | null>(null);
  // 패널에서 읽음 처리한 결과가 종 아이콘에도 반영되도록 닫을 때 다시 조회한다.
  const closePanel = () => {
    setIsOpen(false);
    void refresh();
  };
  useClosePopup(panelRef, closePanel, isOpen);

  // 댓글 좋아요 알림을 누르면 패널은 닫고 기사 상세 팝업을 띄운다.
  // 패널이 닫혀도 팝업이 유지되도록 패널 밖(버튼 컴포넌트)에서 관리한다.
  const {
    openModal: openArticleModal,
    onClose: closeArticleModal,
    initialData: articleData,
  } = useArticleDetailModal();

  return (
    <>
      <button
        type="button"
        onClick={() => setIsOpen(true)}
        aria-label={ariaLabel}
        title="알림"
        className={className}
      >
        <img src={iconSrc} alt="notifications panel open" />
      </button>

      {isOpen && (
        <div className="fixed inset-0 z-50">
          <div className="absolute inset-0 bg-black/20" />

          <div
            ref={panelRef}
            className="absolute inset-y-0 right-0"
            role="dialog"
            aria-modal="true"
            aria-label="알림"
          >
            <NotificationsPanel
              onClose={closePanel}
              onOpenArticle={openArticleModal}
            />
          </div>
        </div>
      )}

      {articleData && (
        <ArticleDetailModal
          onClose={closeArticleModal}
          articleId={articleData.id}
        />
      )}
    </>
  );
}
