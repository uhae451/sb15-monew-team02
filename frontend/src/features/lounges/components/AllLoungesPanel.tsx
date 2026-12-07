import { useEffect, useRef, useState } from "react";
import { Link } from "react-router";
import { getLounges } from "@/api/lounges";
import type { LoungeSort, LoungeSummary } from "@/api/lounges/types";
import { toastApiError } from "@/shared/utils/toastApiError";

const PAGE_SIZE = 30;
const SORTS: { value: LoungeSort; label: string }[] = [
  { value: "POSTS", label: "글 많은 순" },
  { value: "NAME", label: "가나다순" },
];

type Props = {
  keyword: string;
};

/* 전체 라운지 패널: 검색창 아래에 겹쳐 뜨고, 검색어로 걸러지며, 끝까지 내리면 다음 페이지를 불러온다 */
export default function AllLoungesPanel({ keyword }: Props) {
  const [sort, setSort] = useState<LoungeSort>("POSTS");
  const [items, setItems] = useState<LoungeSummary[]>([]);
  const [total, setTotal] = useState(0);
  const [nextPage, setNextPage] = useState<number | null>(null);
  const [loading, setLoading] = useState(false);
  const requestRef = useRef<AbortController | null>(null);
  const query = keyword.trim();

  // 검색어·정렬이 바뀌면 첫 페이지부터 (입력 중에는 잠깐 기다렸다가)
  useEffect(() => {
    const controller = new AbortController();
    requestRef.current?.abort();
    requestRef.current = controller;
    const timer = setTimeout(() => {
      setLoading(true);
      getLounges({ keyword: query, sort, page: 0, size: PAGE_SIZE }, controller.signal)
        .then((page) => {
          setItems(page.content);
          setTotal(page.totalElements);
          setNextPage(page.hasNext && page.nextCursor !== null ? Number(page.nextCursor) : null);
        })
        .catch((error) => {
          if (!controller.signal.aborted) toastApiError(error);
        })
        .finally(() => {
          if (!controller.signal.aborted) setLoading(false);
        });
    }, 250);
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [query, sort]);

  const loadMore = () => {
    if (nextPage === null || loading) return;
    const controller = new AbortController();
    requestRef.current = controller;
    setLoading(true);
    getLounges({ keyword: query, sort, page: nextPage, size: PAGE_SIZE }, controller.signal)
      .then((page) => {
        setItems((prev) => [...prev, ...page.content]);
        setNextPage(page.hasNext && page.nextCursor !== null ? Number(page.nextCursor) : null);
      })
      .catch((error) => {
        if (!controller.signal.aborted) toastApiError(error);
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
  };

  const handleScroll = (e: React.UIEvent<HTMLDivElement>) => {
    const el = e.currentTarget;
    if (el.scrollHeight - el.scrollTop - el.clientHeight < 80) loadMore();
  };

  return (
    <div
      role="dialog"
      aria-label="전체 라운지"
      onScroll={handleScroll}
      className="absolute left-0 right-0 top-[56px] z-20 flex max-h-[420px] flex-col gap-3 overflow-y-auto rounded-[12px] border border-gray-200 bg-white p-4 shadow-lg"
    >
      <div className="flex items-center justify-between">
        <span className="text-14-sb text-gray-700">
          {query ? `"${query}" 라운지 ${total}개` : `전체 라운지 ${total}개`}
        </span>
        <div className="flex gap-1">
          {SORTS.map((s) => (
            <button
              key={s.value}
              type="button"
              onClick={() => setSort(s.value)}
              className={`rounded-full px-3 py-1 text-12-m ${
                sort === s.value ? "bg-cyan-500 text-white" : "bg-gray-100 text-gray-600"
              }`}
            >
              {s.label}
            </button>
          ))}
        </div>
      </div>

      {items.length === 0 && !loading ? (
        <p className="py-6 text-center text-14-r text-gray-400">
          {query ? "찾는 키워드의 라운지가 없어요." : "아직 라운지가 없어요."}
        </p>
      ) : (
        <div className="grid grid-cols-2 gap-2 md:grid-cols-4">
          {items.map((lounge) => (
            <Link
              key={lounge.id}
              to={`/lounges/${lounge.id}`}
              className="flex items-center justify-between gap-2 rounded-[10px] border border-gray-200 bg-white px-3 py-2 hover:border-cyan-400"
            >
              <span className="truncate text-14-m text-gray-800">#{lounge.name}</span>
              <span className="shrink-0 text-12-m text-gray-400">글 {lounge.postCount}</span>
            </Link>
          ))}
        </div>
      )}
      {loading && <p role="status" className="text-center text-12-m text-gray-400">불러오는 중…</p>}
    </div>
  );
}
