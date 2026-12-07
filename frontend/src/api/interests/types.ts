import type { InterestId } from "@/types/ids";
import type { SortDirection } from "@/types/direction";

export type InterestListItem = {
  id: InterestId;
  name: string;
  keywords: string[];
  subscriberCount: number;
  subscribedByMe: boolean;
};

/* 내가 구독 중인 관심사 (관심사 페이지 사이드바, 최근 구독순) */
export type SubscribedInterestItem = {
  id: InterestId;
  name: string;
  keywords: string[];
  subscriberCount: number;
  /* 등록자 닉네임. 등록자가 없거나 탈퇴한 사용자면 null */
  creatorNickname: string | null;
};

/* 관심사 상세 조회 - 응답 */
export type InterestDetail = {
  id: InterestId;
  name: string;
  keywords: string[];
  /* 등록자를 알 수 없거나 탈퇴한 사용자면 null */
  creatorNickname: string | null;
  /* 로그인 사용자가 키워드를 수정할 수 있는지 */
  modifiableByMe: boolean;
};

/* 관심사 정렬 키 */
export type InterestOrderBy = "name" | "subscriberCount";

/* 관심사 목록 조회 */
export type GetInterestsParams = {
  keyword?: string;
  orderBy: InterestOrderBy;
  direction: SortDirection;
  cursor?: string;
  after?: string;
  limit: number;
};

/* 관심사 목록 조회 - 응답 */
export type GetInterestsResponse = {
  content: InterestListItem[];
  nextCursor: string | null;
  nextAfter: string | null;
  size: number;
  totalElements: number;
  hasNext: boolean;
};

/* 관심사 등록 */
export type AddInterestBody = {
  name: string;
  keywords: string[];
};

/* 관심사 등록 - 응답 */
export type AddInterestResponse = InterestListItem;

/* 관심사 구독 */
export type SubscriptionInterestParams = {
  interestId: InterestId;
};

/* 관심사 구독 - 응답 */
export type SubscriptionInterestResponse = {
  id: string;
  interestId: InterestId;
  interestName: string;
  interestKeywords: string[];
  interestSubscriberCount: number;
  createdAt: string;
};

/* 관심사 정보 수정 */
export type UpdateInterestBody = {
  keywords: string[];
};

/* 관심사 정보 수정 - 응답 */
export type UpdateInterestResponse = InterestListItem;

/* 온톨로지 추천 사유 유형 */
export type RecommendationReasonType =
  | "CROSS_INTERSECTION"
  | "CROSS_RELATION"
  | "CHILD_TOPIC"
  | "SIBLING_TOPIC"
  | "PARENT_TOPIC"
  | "CHILD_KEYWORD"
  | "SIBLING_KEYWORD"
  | "EXPLORE";

/* 온톨로지 추천 관심사 항목 */
export type RecommendedInterestItem = {
  recommendationKey: string;
  nodeId: string;
  name: string;
  suggestedKeywords: string[];
  existsInDb: boolean;
  existingInterestId: InterestId | null;
  reasonType: RecommendationReasonType;
  seedNames: string[];
  depth: number;
  score: number;
};

/* 온톨로지 추천 키워드 항목 */
export type RecommendedKeywordItem = {
  recommendationKey: string;
  nodeId: string;
  targetInterestName: string;
  targetInterestId: InterestId | null;
  targetSubscribedByMe: boolean;
  keyword: string;
  reasonType: RecommendationReasonType;
  seedNames: string[];
  depth: number;
  score: number;
};

/* 맞춤 관심사·키워드 추천 조회 파라미터 */
export type GetInterestRecommendationsParams = {
  maxDepth?: number;
  interestLimit?: number;
  keywordLimit?: number;
  includeFallback?: boolean;
};

/* 맞춤 관심사·키워드 추천 조회 - 응답 */
export type InterestRecommendationResponse = {
  recommendedInterests: RecommendedInterestItem[];
  recommendedKeywords: RecommendedKeywordItem[];
};

/* 추천 관심사 수락(구독 또는 지연 생성 후 구독) 요청 */
export type AcceptRecommendationBody = {
  interestName: string;
  keywords: string[];
};

/* 추천 관심사 수락 - 응답 */
export type AcceptRecommendationResponse = {
  interest: InterestListItem;
  subscription: SubscriptionInterestResponse;
  createdNewInterest: boolean;
  newlySubscribed: boolean;
  addedKeywords: string[];
};

