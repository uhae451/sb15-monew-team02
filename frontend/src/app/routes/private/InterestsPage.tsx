import Button from "@/shared/components/button/Button";
import plusIcon from "@/assets/icons/plus.svg";
import SearchBar from "@/shared/components/SearchBar";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import SelectBox from "@/shared/components/SelectBox";
import InterestCard from "@/features/interests/components/InterestCard";
import RecommendedInterestCard from "@/features/interests/components/RecommendedInterestCard";
import { useAuthInfo } from "@/features/auth/hooks/useAuthInfo";
import {
  acceptInterestRecommendation,
  addInterest,
  deleteInterestSubscription,
  getInterestRecommendations,
  getInterests,
  getSubscribedInterests,
  subscribeInterest,
  updateInterest,
} from "@/api/interests";
import type {
  AddInterestBody,
  InterestListItem,
  InterestOrderBy,
  RecommendedInterestItem,
  SubscribedInterestItem,
} from "@/api/interests/types";
import type { SortDirection } from "@/types/direction";
import type { InterestId } from "@/types/ids";
import { toast } from "react-toastify";
import UpdateModal from "@/shared/components/modal/UpdateModal";
import useUpdateModal from "@/shared/hooks/useUpdateModal";
import { useSearchParams } from "react-router-dom";
import EmptyState from "@/shared/components/EmptyState";
import type { AxiosError } from "axios";
import Skeleton from "@/shared/components/Skeleton";

interface ApiErrorResponse {
  message: string;
  code: string;
  timestamp: string;
  details?: Record<string, unknown>;
  exceptionType?: string;
  status?: number;
}

export default function InterestsPage() {
  const [interests, setInterests] = useState<InterestListItem[]>([]);
  // "구독 중" 보기: 내가 구독 중인 관심사 전체 (검색·정렬은 화면에서 처리)
  const [subscribedInterests, setSubscribedInterests] = useState<
    SubscribedInterestItem[]
  >([]);
  // 왼쪽 사이드바: 온톨로지 기반 추천 관심사 큐 (X 클릭 시 무한반복 순환)
  const [recommendedInterests, setRecommendedInterests] = useState<
    RecommendedInterestItem[]
  >([]);
  const [recommendationIndex, setRecommendationIndex] = useState(0);
  const [isRecommendationLoading, setIsRecommendationLoading] = useState(false);
  const [isAcceptingRecommendation, setIsAcceptingRecommendation] =
    useState(false);
  // 체크로 수락하면 현재 화면에서 부드럽게 fade-out 후 숨기고, 페이지 재진입 시 다시 표시
  const [isRecommendationFadingOut, setIsRecommendationFadingOut] =
    useState(false);
  const [isRecommendationHidden, setIsRecommendationHidden] = useState(false);
  const fadeOutTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const sortOptions = ["이름", "구독자수"];
  const orderOptions = ["내림차순", "오름차순"];
  const viewOptions = ["전체", "구독 중"];

  const [searchParams, setSearchParams] = useSearchParams();

  const [isLoading, setIsLoading] = useState(false);
  const [hasNext, setHasNext] = useState(false);
  const [nextCursor, setNextCursor] = useState<string | null>(null);
  const [nextAfter, setNextAfter] = useState<string | null>(null);

  const observerRef = useRef<IntersectionObserver>(null);
  const lastElementRef = useRef<HTMLDivElement>(null);

  const keyword = searchParams.get("keyword") || "";
  const orderByParam = searchParams.get("orderBy");
  const orderBy: InterestOrderBy =
    orderByParam === "name" || orderByParam === "subscriberCount"
      ? orderByParam
      : "name";

  const directionParam = searchParams.get("direction");
  const direction: SortDirection =
    directionParam === "ASC" || directionParam === "DESC"
      ? directionParam
      : "DESC";

  const [sortBy, setSortBy] = useState("이름");
  const [sortOrder, setSortOrder] = useState("내림차순");

  const limit = searchParams.get("limit") || "6";

  const isSubscribedView = searchParams.get("view") === "subscribed";

  const { userId } = useAuthInfo();

  const { isOpen, openModal, onClose } = useUpdateModal();

  const fetchInitialData = useCallback(async () => {
    if (!userId) {
      return;
    }

    setIsLoading(true);

    try {
      const params = {
        keyword,
        orderBy,
        direction,
        limit: parseInt(limit),
      };
      const response = await getInterests(params, userId);
      setInterests(response.content);
      setHasNext(response.hasNext);
      setNextCursor(response.nextCursor);
      setNextAfter(response.nextAfter);
    } catch (error) {
      console.error("API 에러:", error);
    } finally {
      setIsLoading(false);
    }
  }, [keyword, orderBy, direction, limit, userId]);

  const fetchMoreData = useCallback(async () => {
    if (!userId || !hasNext || isLoading) return;

    setIsLoading(true);
    try {
      const params = {
        keyword,
        orderBy,
        direction,
        limit: parseInt(limit),
        cursor: nextCursor || undefined,
        after: nextAfter || undefined,
      };

      const response = await getInterests(params, userId);
      setInterests((prev) => [...prev, ...response.content]);
      setHasNext(response.hasNext);
      setNextCursor(response.nextCursor);
      setNextAfter(response.nextAfter);
    } catch (error) {
      console.error("API 에러:", error);
    } finally {
      setIsLoading(false);
    }
  }, [
    keyword,
    orderBy,
    direction,
    limit,
    userId,
    hasNext,
    isLoading,
    nextCursor,
    nextAfter,
  ]);

  useEffect(() => {
    if (isLoading) return;

    if (observerRef.current) {
      observerRef.current.disconnect();
    }

    observerRef.current = new IntersectionObserver(
      (entries) => {
        if (entries[0].isIntersecting && hasNext) {
          fetchMoreData();
        }
      },
      {
        threshold: 0,
        rootMargin: "0px 0px 200px 0px",
      },
    );

    if (lastElementRef.current) {
      observerRef.current.observe(lastElementRef.current);
    }

    return () => {
      if (observerRef.current) observerRef.current.disconnect();
    };
  }, [hasNext, isLoading, fetchMoreData]);

  useEffect(() => {
    setSortBy(orderBy === "name" ? "이름" : "구독자수");
    setSortOrder(direction === "DESC" ? "내림차순" : "오름차순");
    if (!isSubscribedView) fetchInitialData();
  }, [fetchInitialData, orderBy, direction, isSubscribedView]);

  const fetchSubscribedInterests = useCallback(async () => {
    if (!userId) return;

    try {
      setSubscribedInterests(await getSubscribedInterests());
    } catch (error) {
      console.error("API 에러:", error);
    }
  }, [userId]);

  const fetchRecommendations = useCallback(async () => {
    if (!userId) return;

    setIsRecommendationLoading(true);
    try {
      const response = await getInterestRecommendations(
        {
          maxDepth: 3,
          interestLimit: 50,
          keywordLimit: 1,
          includeFallback: true,
        },
        userId,
      );
      setRecommendedInterests(response.recommendedInterests);
      setRecommendationIndex(0);
    } catch (error) {
      console.error("추천 관심사 조회 에러:", error);
    } finally {
      setIsRecommendationLoading(false);
    }
  }, [userId]);

  useEffect(() => {
    if (isSubscribedView) fetchSubscribedInterests();
  }, [fetchSubscribedInterests, isSubscribedView]);

  useEffect(() => {
    fetchRecommendations();
  }, [fetchRecommendations]);

  useEffect(() => {
    return () => {
      if (fadeOutTimerRef.current) {
        clearTimeout(fadeOutTimerRef.current);
      }
    };
  }, []);

  const currentRecommendation =
    recommendedInterests.length > 0
      ? recommendedInterests[recommendationIndex % recommendedInterests.length]
      : null;

  const handleAcceptRecommendation = async (item: RecommendedInterestItem) => {
    if (!userId || isAcceptingRecommendation || isRecommendationFadingOut) {
      return;
    }

    setIsAcceptingRecommendation(true);
    try {
      const keywords =
        item.suggestedKeywords.length > 0
          ? item.suggestedKeywords
          : [item.name];
      const result = await acceptInterestRecommendation(
        { interestName: item.name, keywords },
        userId,
      );

      toast.success(
        result.createdNewInterest
          ? `'${result.interest.name}' 관심사가 추가되고 구독되었습니다.`
          : `'${result.interest.name}' 관심사를 구독했습니다.`,
      );

      // 수락 즉시 fade-out 후 현재 페이지 방문 동안 숨김 (다시 관심사 목록에 진입하면 재노출)
      setIsRecommendationFadingOut(true);
      fadeOutTimerRef.current = setTimeout(() => {
        setIsRecommendationHidden(true);
      }, 300);

      await (isSubscribedView
        ? fetchSubscribedInterests()
        : fetchInitialData());
    } catch (error) {
      console.error(error);
      const axiosError = error as AxiosError<ApiErrorResponse>;
      toast.error(
        axiosError.response?.data?.message ||
          "추천 관심사 처리에 실패했습니다.",
      );
    } finally {
      setIsAcceptingRecommendation(false);
    }
  };

  const handleSkipRecommendation = () => {
    if (recommendedInterests.length === 0) return;
    if (recommendedInterests.length === 1) {
      fetchRecommendations();
      return;
    }
    setRecommendationIndex((prev) => (prev + 1) % recommendedInterests.length);
  };

  // 구독 목록은 한 번에 받아오므로 목록 조회 API와 같은 규칙(이름·키워드 부분일치, 같은 값이면 id순)으로 화면에서 거르고 정렬
  const visibleSubscribedInterests = useMemo(() => {
    const sign = direction === "ASC" ? 1 : -1;
    return subscribedInterests
      .filter(
        (interest) =>
          !keyword ||
          interest.name.includes(keyword) ||
          interest.keywords.some((k) => k.includes(keyword)),
      )
      .sort((a, b) => {
        const byField =
          orderBy === "name"
            ? a.name.localeCompare(b.name, "ko")
            : a.subscriberCount - b.subscriberCount;
        return sign * (byField || a.id.localeCompare(b.id));
      });
  }, [subscribedInterests, keyword, orderBy, direction]);

  const handleSubScribeClick = async (
    interestId: InterestId,
    currentSubscribed: boolean,
  ) => {
    if (!userId) return;

    try {
      if (currentSubscribed) {
        await deleteInterestSubscription(interestId, userId);
        // "구독 중" 보기에서는 구독 취소한 관심사를 바로 뺀다
        setSubscribedInterests((prev) =>
          prev.filter((interest) => interest.id !== interestId),
        );
      } else {
        await subscribeInterest(interestId, userId);
      }
      setInterests((prev) =>
        prev.map((interest) =>
          interest.id === interestId
            ? {
                ...interest,
                subscribedByMe: !currentSubscribed,
                subscriberCount: currentSubscribed
                  ? interest.subscriberCount - 1
                  : interest.subscriberCount + 1,
              }
            : interest,
        ),
      );
      if (!isRecommendationFadingOut && !isRecommendationHidden) {
        fetchRecommendations();
      }
    } catch (error) {
      console.error(error);

      toast.error(currentSubscribed ? "구독 취소 실패" : "구독 실패");
    }
  };

  const handleAddInterest = async (data: AddInterestBody) => {
    try {
      await addInterest(data);

      fetchInitialData();
      if (!isRecommendationFadingOut && !isRecommendationHidden) {
        fetchRecommendations();
      }

      onClose();
    } catch (error) {
      console.error(error);
      if (error && typeof error === "object" && "response" in error) {
        console.error(error);

        const axiosError = error as AxiosError<ApiErrorResponse>;
        const errorMessage =
          axiosError.response?.data?.message ||
          axiosError.message ||
          "오류가 발생했습니다.";

        toast.error(errorMessage);
      }
    }
  };

  const handleSaveKeyword = async (
    interestId: InterestId,
    keywords: string[],
  ) => {
    try {
      await updateInterest(interestId, { keywords });
      await (isSubscribedView ? fetchSubscribedInterests() : fetchInitialData());
      toast.success("키워드 수정 성공");
    } catch (error) {
      console.error(error);
      // 서버가 보낸 사유(예: 본인이 등록한 관심사만 수정 가능 - ITR_007)를 우선 표시
      const axiosError = error as AxiosError<ApiErrorResponse>;
      toast.error(axiosError.response?.data?.message || "키워드 수정 실패");
    }
  };

  const handleSearch = (searchKeyword: string) => {
    if ((searchKeyword ?? "") === keyword) return;
    setSearchParams((prev) => {
      const newParams = new URLSearchParams(prev);
      if (searchKeyword) {
        newParams.set("keyword", searchKeyword);
      } else {
        newParams.delete("keyword");
      }
      return newParams;
    });
  };

  const handleSortOptions = (value: string) => {
    const newSort = value === "이름" ? "name" : "subscriberCount";

    setSearchParams((prev) => {
      const newParams = new URLSearchParams(prev);
      newParams.set("orderBy", newSort);
      return newParams;
    });
  };

  const handleViewOptions = (value: string) => {
    setSearchParams((prev) => {
      const newParams = new URLSearchParams(prev);
      if (value === "구독 중") {
        newParams.set("view", "subscribed");
      } else {
        newParams.delete("view");
      }
      return newParams;
    });
  };

  const handleOrderOptions = (value: string) => {
    const newOrder = value === "오름차순" ? "ASC" : "DESC";

    setSearchParams((prev) => {
      const newParams = new URLSearchParams(prev);
      newParams.set("direction", newOrder);
      return newParams;
    });
  };

  const listItems = isSubscribedView
    ? visibleSubscribedInterests.map((interest) => ({
        ...interest,
        subscribedByMe: true,
      }))
    : interests;

  const emptyMessage = keyword
    ? "검색 결과가 없습니다."
    : isSubscribedView
      ? "구독 중인 관심사가 없습니다."
      : "아직 등록한 관심사가 없습니다.";

  return (
    <div>
      {/* 추천 사이드바(220px) + 간격(32px) + 관심사 영역(1200px) */}
      <div className="w-[1452px] mx-auto">
        <div className="w-[1200px] ml-[252px] flex justify-between items-center">
          <div className="text-left">
            <h1 className="text-24-b text-gray-900">관심사 목록</h1>
            <p className="text-16-m text-gray-500 mt-3">
              구독 중인 관심사를 관리하고, 새로운 관심사를 등록해보세요.
            </p>
          </div>
          <Button
            className="min-w-[186px] flex justify-center items-center"
            onClick={openModal}
          >
            <img src={plusIcon} className="w-5 h-5" alt="추가" />
            관심사 등록
          </Button>

          <UpdateModal
            isOpen={isOpen}
            onClose={onClose}
            onSave={handleAddInterest}
          />
        </div>
        <div className="flex gap-8 mt-10">
          {/* 왼쪽 추천 사이드바: 추천 카드 상단을 관심사 카드 첫 줄 높이(72px)에 맞추고 스크롤 시 고정 */}
          <aside
            aria-labelledby={
              isRecommendationHidden ? undefined : "recommended-interest-heading"
            }
            className="w-[220px] shrink-0 mt-[44px] self-start sticky top-24"
          >
            {!isRecommendationHidden && (
              <div
                className={`transition-all duration-300 ease-out ${
                  isRecommendationFadingOut
                    ? "opacity-0 -translate-y-1 pointer-events-none"
                    : "opacity-100 translate-y-0"
                }`}
              >
                <RecommendedInterestCard
                  recommendation={currentRecommendation}
                  isLoading={
                    isRecommendationLoading && recommendedInterests.length === 0
                  }
                  isAccepting={
                    isAcceptingRecommendation || isRecommendationFadingOut
                  }
                  onAccept={handleAcceptRecommendation}
                  onSkip={handleSkipRecommendation}
                />
              </div>
            )}
          </aside>

          <div className="w-[1200px] shrink-0">
            <div className="flex justify-between items-center">
              <div className="flex justify-center items-center gap-3 ">
                <SelectBox
                  items={viewOptions}
                  value={isSubscribedView ? "구독 중" : "전체"}
                  onChange={handleViewOptions}
                  className="w-24 h-10"
                />
                <SelectBox
                  items={sortOptions}
                  value={sortBy}
                  onChange={handleSortOptions}
                  className="w-24 h-10"
                />
                <SelectBox
                  items={orderOptions}
                  value={sortOrder}
                  onChange={handleOrderOptions}
                  className="w-24 h-10"
                />
              </div>
              <SearchBar width="w-[304px]" onSearch={handleSearch} />
            </div>
            <div className="mt-4 min-w-2xs">
              {listItems.length === 0 ? (
                <div className="flex justify-center items-center min-h-[200px] mt-30">
                  <EmptyState message={emptyMessage} />
                </div>
              ) : (
                <div className="mt-4 grid grid-cols-3 gap-4">
                  {listItems.map((interest, index) => (
                    <div
                      className="w-[386px] h-[232px]"
                      key={interest.id}
                      // 무한 스크롤은 "전체" 보기에서만 (구독 목록은 한 번에 받아옴)
                      ref={
                        !isSubscribedView && index === listItems.length - 1
                          ? lastElementRef
                          : null
                      }
                    >
                      <InterestCard
                        interestId={interest.id}
                        name={interest.name}
                        keywords={interest.keywords}
                        subscriberCount={interest.subscriberCount}
                        isSubscribed={interest.subscribedByMe}
                        onSubscribeClick={handleSubScribeClick}
                        onSaveKeyword={handleSaveKeyword}
                      />
                    </div>
                  ))}
                </div>
              )}

              {isLoading && <Skeleton className="h-[232px] mx-4" />}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
