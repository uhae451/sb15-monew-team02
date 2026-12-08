import { http } from "@/shared/lib/http";
import type * as T from "@/api/interests/types";
import type { UserId, InterestId } from "@/types/ids";

/* 로그인 사용자가 생성한 관심사 조회 */
export async function getCreatedInterests(signal?: AbortSignal): Promise<T.InterestListItem[]> {
  const { data } = await http.get<T.InterestListItem[]>("/interests/me", { signal });
  return data;
}

/* 로그인 사용자가 구독 중인 관심사 조회 (최근 구독순) */
export async function getSubscribedInterests(
  signal?: AbortSignal,
): Promise<T.SubscribedInterestItem[]> {
  const { data } = await http.get<T.SubscribedInterestItem[]>(
    "/interests/subscriptions/me",
    { signal },
  );
  return data;
}

/* 관심사 상세 조회 */
export async function getInterestDetail(
  interestId: InterestId,
  signal?: AbortSignal,
): Promise<T.InterestDetail> {
  const { data } = await http.get<T.InterestDetail>(`/interests/${interestId}`, { signal });
  return data;
}

/* 관심사 목록 조회 */
export async function getInterests(
  params: T.GetInterestsParams,
  requestUserId: UserId,
): Promise<T.GetInterestsResponse> {
  const { data } = await http.get<T.GetInterestsResponse>("/interests", {
    params,
    headers: { "Monew-Request-User-ID": requestUserId },
  });
  return data;
}

/* 관심사 등록 */
export async function addInterest(
  body: T.AddInterestBody,
): Promise<T.AddInterestResponse> {
  const { data } = await http.post<T.AddInterestResponse>("/interests", body);
  return data;
}

/* 관심사 구독 */
export async function subscribeInterest(
  interestId: InterestId,
  requestUserId: UserId,
): Promise<T.SubscriptionInterestResponse> {
  const { data } = await http.post<T.SubscriptionInterestResponse>(
    `/interests/${interestId}/subscriptions`,
    undefined,
    { headers: { "Monew-Request-User-ID": requestUserId } },
  );
  return data;
}

/* 관심사 정보 수정 */
export async function updateInterest(
  interestId: InterestId,
  keywords: T.UpdateInterestBody,
  signal?: AbortSignal,
): Promise<T.UpdateInterestResponse> {
  const { data } = await http.patch<T.UpdateInterestResponse>(
    `/interests/${interestId}`,
    keywords,
    { signal },
  );
  return data;
}

/* 관심사 구독 취소 */
export async function deleteInterestSubscription(
  interestId: InterestId,
  requestUserId: UserId,
): Promise<void> {
  await http.delete<void>(`/interests/${interestId}/subscriptions`, {
    headers: { "Monew-Request-User-ID": requestUserId },
  });
}

/* 관심사 물리 삭제 */
export async function deleteInterest(interestId: InterestId, signal?: AbortSignal): Promise<void> {
  await http.delete<void>(`/interests/${interestId}`, { signal });
}

/* 온톨로지 기반 추천 관심사 조회 */
export async function getInterestRecommendations(
  params: T.GetInterestRecommendationsParams,
  requestUserId: UserId,
  signal?: AbortSignal,
): Promise<T.InterestRecommendationResponse> {
  const { data } = await http.get<T.InterestRecommendationResponse>(
    "/interests/recommendations",
    {
      params,
      headers: { "Monew-Request-User-ID": requestUserId },
      signal,
    },
  );
  return data;
}

/* 추천 관심사 수락 (이미 존재하면 구독, 없으면 관심사 추가 후 구독) */
export async function acceptInterestRecommendation(
  body: T.AcceptRecommendationBody,
  requestUserId: UserId,
): Promise<T.AcceptRecommendationResponse> {
  const { data } = await http.post<T.AcceptRecommendationResponse>(
    "/interests/recommendations/accept",
    body,
    {
      headers: { "Monew-Request-User-ID": requestUserId },
    },
  );
  return data;
}


/* 모뉴 트렌드: 관심사별 구독자 수 추이와 상승률 상위 관심사 */
export async function getInterestTrends(
  unit: T.InterestTrendUnit,
  signal?: AbortSignal,
): Promise<T.InterestTrendResponse> {
  const { data } = await http.get<T.InterestTrendResponse>("/interests/trends", {
    params: { unit },
    signal,
  });
  return data;
}
