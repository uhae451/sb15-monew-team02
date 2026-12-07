import bellIconUrl from "@/assets/icons/bell.svg";
import heartIconUrl from "@/assets/icons/like-active.svg";
import commentIconUrl from "@/assets/icons/comment.svg";
import type { NotificationsItem } from "@/api/notifications/types";

type TypeIconProps = {
  type: NotificationsItem["resourceType"];
  className?: string;
};

export default function NotificationsTypeIcon({
  type,
  className,
}: TypeIconProps) {
  if (type === "lounge_post") {
    return <img src={commentIconUrl} alt="" className={className} />;
  }
  if (type === "comment") {
    return <img src={heartIconUrl} alt="" className={className} />;
  }
  return <img src={bellIconUrl} alt="" className={className} />;
}
