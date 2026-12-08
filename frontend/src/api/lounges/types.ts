import type { ArticleId, UUID } from "@/types/ids";

export type LoungeId = UUID;
export type LoungePostId = UUID;
export type PostCommentId = UUID;
export type PollOptionId = UUID;

/* 라운지 목록용 요약 (recentArticleCount: 최근 7일 기사 수) */
export type LoungeSummary = {
  id: LoungeId;
  name: string;
  postCount: number;
  recentArticleCount: number;
  lastPostAt: string | null;
  createdAt: string;
};

export type LoungeSort = "POSTS" | "NAME";

export type LoungeSummaryPage = {
  content: LoungeSummary[];
  nextCursor: string | null;
  size: number;
  totalElements: number;
  hasNext: boolean;
};

/* 요즘 핫한 라운지: 최근 7일 새 글·댓글·좋아요와 점수(새 글×3 + 댓글×2 + 좋아요×1) */
export type HotLounge = {
  id: LoungeId;
  name: string;
  weeklyPostCount: number;
  weeklyCommentCount: number;
  weeklyLikeCount: number;
  score: number;
  lastPostAt: string | null;
};

export type LoungeHome = {
  myLounges: LoungeSummary[];
  hotLounges: HotLounge[];
};

export type LoungeDetail = {
  id: LoungeId;
  name: string;
  postCount: number;
  articleCount: number;
  recentArticleCount: number;
  relatedInterests: string[];
  subscribedByMe: boolean;
  lastPostAt: string | null;
  createdAt: string;
};

export type LoungeArticle = {
  id: ArticleId;
  source: string;
  sourceUrl: string;
  title: string;
  publishDate: string;
  summary: string;
};

export type LoungeTag = { id: LoungeId; name: string };

export type PostAuthor = { id: UUID; nickname: string };

export type PollOption = {
  id: PollOptionId;
  content: string;
  voteCount: number;
  percent: number;
};

export type Poll = {
  id: UUID;
  question: string;
  endsAt: string;
  closed: boolean;
  totalVotes: number;
  /* 1·2위 득표율 차이 10%p 이내 */
  split: boolean;
  myOptionId: PollOptionId | null;
  options: PollOption[];
};

export type LoungePost = {
  id: LoungePostId;
  title: string;
  content: string;
  author: PostAuthor;
  article: LoungeArticle;
  lounges: LoungeTag[];
  likeCount: number;
  commentCount: number;
  likedByMe: boolean;
  hasPoll: boolean;
  /* 글 상세에서만 채워진다 */
  poll: Poll | null;
  createdAt: string;
  /* 제목·내용을 고친 시각 (고친 적 없으면 null) */
  editedAt: string | null;
};

export type LoungePostPage = {
  content: LoungePost[];
  nextCursor: string | null;
  nextAfter: string | null;
  size: number;
  totalElements: number;
  hasNext: boolean;
};

export type PollDuration = "DAY" | "THREE_DAYS" | "WEEK";
export type PopularPeriod = "DAY" | "WEEK" | "MONTH";

export type CreatePollBody = {
  question: string;
  options: string[];
  duration: PollDuration;
};

export type CreatePostBody = {
  articleId: ArticleId;
  loungeIds: LoungeId[];
  title: string;
  content: string;
  poll?: CreatePollBody | null;
};

export type PostComment = {
  id: PostCommentId;
  postId: LoungePostId;
  parentId: PostCommentId | null;
  author: PostAuthor;
  content: string | null;
  deleted: boolean;
  createdAt: string;
  /* 제목·내용을 고친 시각 (고친 적 없으면 null) */
  editedAt: string | null;
};

export type PostLike = {
  postId: LoungePostId;
  likeCount: number;
  likedByMe: boolean;
};
