import { useCallback, useEffect, useState } from "react";
import { useNavigate, useParams } from "react-router";
import { getHotPosts, getLatestPosts, getLounge, getPollPosts } from "@/api/lounges";
import type { LoungeDetail, LoungePost } from "@/api/lounges/types";
import PostCard from "@/features/lounges/components/PostCard";
import PollPostCard from "@/features/lounges/components/PollPostCard";
import { loungeVisits } from "@/features/lounges/lib/loungeVisits";
import { useAuthInfo } from "@/features/auth/hooks/useAuthInfo";
import Button from "@/shared/components/button/Button";
import EmptyState from "@/shared/components/EmptyState";
import { toastApiError } from "@/shared/utils/toastApiError";

type FeedTab = "latest" | "polls";

/* 라운지 페이지: 헤더(키워드·관련 관심사·기사·글 수·구독 상태), [최신 글 | 투표] 탭, 이번 주 핫한 글, 글쓰기
 * - 최신 글: 10개씩, 더 보기
 * - 투표: 10개씩, 진행 중인 투표가 위, 마감된 투표가 아래 (각각 최신 글 순) */
export default function LoungePage() {
  const { loungeId = "" } = useParams();
  const { userId } = useAuthInfo();
  const navigate = useNavigate();
  const [lounge, setLounge] = useState<LoungeDetail | null>(null);
  const [posts, setPosts] = useState<LoungePost[]>([]);
  const [next, setNext] = useState<{ cursor: string | null; after: string | null; hasNext: boolean }>({
    cursor: null,
    after: null,
    hasNext: false,
  });
  const [hot, setHot] = useState<LoungePost[]>([]);
  const [tab, setTab] = useState<FeedTab>("latest");
  const [polls, setPolls] = useState<LoungePost[] | null>(null);
  const [pollNextPage, setPollNextPage] = useState<number | null>(null);

  const load = useCallback(
    (signal?: AbortSignal) => {
      Promise.all([getLounge(loungeId, signal), getLatestPosts(loungeId, {}, signal), getHotPosts(loungeId, signal)])
        .then(([detail, page, hotPosts]) => {
          setLounge(detail);
          setPosts(page.content);
          setNext({ cursor: page.nextCursor, after: page.nextAfter, hasNext: page.hasNext });
          setHot(hotPosts);
          setPolls(null);
          loungeVisits.markVisited(userId, loungeId);
        })
        .catch((error) => {
          if (!signal?.aborted) toastApiError(error);
        });
    },
    [loungeId, userId],
  );

  useEffect(() => {
    const controller = new AbortController();
    load(controller.signal);
    return () => controller.abort();
  }, [load]);

  useEffect(() => {
    if (tab !== "polls" || polls !== null) return;
    const controller = new AbortController();
    getPollPosts(loungeId, {}, controller.signal)
      .then((page) => {
        setPolls(page.content);
        setPollNextPage(page.hasNext && page.nextCursor ? Number(page.nextCursor) : null);
      })
      .catch((error) => {
        if (!controller.signal.aborted) toastApiError(error);
      });
    return () => controller.abort();
  }, [tab, polls, loungeId]);

  const loadMorePolls = async () => {
    if (pollNextPage === null) return;
    try {
      const page = await getPollPosts(loungeId, { page: pollNextPage });
      setPolls((prev) => [...(prev ?? []), ...page.content]);
      setPollNextPage(page.hasNext && page.nextCursor ? Number(page.nextCursor) : null);
    } catch (error) {
      toastApiError(error);
    }
  };

  const loadMore = async () => {
    try {
      const page = await getLatestPosts(loungeId, { cursor: next.cursor, after: next.after });
      setPosts((prev) => [...prev, ...page.content]);
      setNext({ cursor: page.nextCursor, after: page.nextAfter, hasNext: page.hasNext });
    } catch (error) {
      toastApiError(error);
    }
  };

  if (!lounge) return null;

  return (
    <div className="mx-auto flex w-full max-w-[1100px] flex-col gap-6 pb-16">
      <header className="flex items-start justify-between gap-4 rounded-[16px] bg-white border border-gray-200 p-6">
        <div className="flex flex-col gap-2">
          <h1 className="text-24-b text-gray-900">#{lounge.name}</h1>
          <p className="text-14-m text-gray-500">
            기사 {lounge.articleCount} (최근 7일 {lounge.recentArticleCount}) · 글 {lounge.postCount}
          </p>
          {lounge.relatedInterests.length > 0 && (
            <p className="text-12-m text-gray-500">관련 관심사: {lounge.relatedInterests.join(", ")}</p>
          )}
          <span
            className={`w-fit rounded-full px-2 py-0.5 text-12-sb ${
              lounge.subscribedByMe ? "bg-cyan-100 text-cyan-700" : "bg-gray-100 text-gray-500"
            }`}
          >
            {lounge.subscribedByMe ? "내 관심사에 있는 키워드" : "구독하지 않은 키워드"}
          </span>
        </div>
        <Button size="sm" className="px-5" onClick={() => navigate(`/lounges/write?loungeId=${loungeId}`)}>
          ✏️ 글쓰기
        </Button>
      </header>

      <div className="flex gap-8">
        <section className="flex flex-1 flex-col gap-3">
          <div role="tablist" aria-label="라운지 글 보기" className="flex gap-1 border-b border-gray-200">
            {(
              [
                ["latest", "최신 글"],
                ["polls", "투표"],
              ] as const
            ).map(([value, label]) => (
              <button
                key={value}
                type="button"
                role="tab"
                aria-selected={tab === value}
                onClick={() => setTab(value)}
                className={`-mb-px border-b-2 px-4 py-2 text-16-sb transition ${
                  tab === value ? "border-cyan-500 text-cyan-700" : "border-transparent text-gray-500 hover:text-gray-800"
                }`}
              >
                {label}
              </button>
            ))}
          </div>
          {tab === "latest" && (
            <>
              {posts.length === 0 ? (
                <EmptyState message="아직 글이 없어요. 기사를 인용해 첫 글을 남겨 보세요." className="py-10" />
              ) : (
                posts.map((post) => <PostCard key={post.id} post={post} fromLoungeId={loungeId} />)
              )}
              {next.hasNext && (
                <Button size="sm" variant="secondary" onClick={() => void loadMore()}>
                  더 보기
                </Button>
              )}
            </>
          )}
          {tab === "polls" && polls !== null && (
            <>
              {polls.length === 0 ? (
                <EmptyState message="아직 투표가 없어요. 글쓰기에서 투표를 붙여 보세요." className="py-10" />
              ) : (
                polls.map((post) => <PollPostCard key={post.id} post={post} fromLoungeId={loungeId} />)
              )}
              {pollNextPage !== null && (
                <Button size="sm" variant="secondary" onClick={() => void loadMorePolls()}>
                  더 보기
                </Button>
              )}
            </>
          )}
        </section>
        <aside className="flex w-[340px] shrink-0 flex-col gap-3">
          <h2 className="text-18-b text-gray-900">🔥 이번 주 핫한 글</h2>
          {hot.length === 0 ? (
            <p className="text-14-r text-gray-400">이번 주에 반응이 많은 글이 아직 없어요.</p>
          ) : (
            hot.map((post, index) => <PostCard key={post.id} post={post} rank={index + 1} fromLoungeId={loungeId} />)
          )}
        </aside>
      </div>

    </div>
  );
}
