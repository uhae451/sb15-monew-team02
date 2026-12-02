import NotificationsTypeIcon from "@/features/notifications/components/NotificationsTypeIcon";
import NotificationContentText from "@/features/notifications/components/NotificationContentText";
import checkIconUrl from "@/assets/icons/check-default.svg";
import { formatTimeAgo } from "@/shared/utils/formatTimeAgo";
import type { NotificationsItem } from "@/api/notifications/types";

type NotificationCardProps = {
  item: NotificationsItem;
  onConfirm: (id: NotificationsItem["id"]) => void;
  onOpen: (item: NotificationsItem) => void;
};

export default function NotificationCard({
  item,
  onConfirm,
  onOpen,
}: NotificationCardProps) {
  const timeText = formatTimeAgo(item.createdAt);
  const isRead = item.confirmed;

  return (
    <article
      className={`flex items-center justify-between cursor-pointer hover:border-cyan-400
      w-full min-h-[80px] border rounded-xl p-4 gap-2.5 ${
        isRead ? "bg-gray-50 border-gray-200 opacity-60" : "bg-white border-cyan-200"
      }`}
      role="button"
      tabIndex={0}
      aria-label={isRead ? "읽은 알림" : "읽지 않은 알림"}
      onClick={() => onOpen(item)}
      onKeyDown={(e) => {
        if (e.key === "Enter" || e.key === " ") {
          e.preventDefault();
          onOpen(item);
        }
      }}
    >
      <div className="flex items-start w-full">
        <NotificationsTypeIcon type={item.resourceType} className="mr-2" />

        <div className="flex items-start justify-between w-full">
          <div className="flex flex-col gap-1">
            <NotificationContentText item={item} />
            <p className="text-14-m text-gray-400">
              {timeText}
              {isRead ? " · 읽음" : ""}
            </p>
          </div>

          {!isRead && (
            <button
              type="button"
              aria-label="읽음 처리"
              title="읽음 처리"
              className="flex items-center gap-1 shrink-0 text-14-m text-cyan-500"
              onClick={(e) => {
                e.stopPropagation();
                onConfirm(item.id);
              }}
            >
              <img src={checkIconUrl} alt="" className="h-4" />
              읽음
            </button>
          )}
        </div>
      </div>
    </article>
  );
}
