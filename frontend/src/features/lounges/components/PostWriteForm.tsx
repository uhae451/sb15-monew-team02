import { useEffect, useState } from "react";
import { toast } from "react-toastify";
import { createPost, getLoungeArticles, getLoungesOfArticle } from "@/api/lounges";
import type { LoungeArticle, LoungePost, LoungeTag, PollDuration } from "@/api/lounges/types";
import Button from "@/shared/components/button/Button";
import { toastApiError } from "@/shared/utils/toastApiError";

type Props = {
  /* 라운지 페이지에서 열 때: 이 라운지의 최근 기사에서 고르고, 이 라운지를 기본 선택 */
  loungeId?: string;
  /* 기사 팝업에서 열 때: 이 기사로 고정 */
  fixedArticle?: LoungeArticle;
  onCancel: () => void;
  onCreated: (post: LoungePost) => void;
};

const MAX_LOUNGES = 3;
const DURATIONS: { value: PollDuration; label: string }[] = [
  { value: "DAY", label: "하루" },
  { value: "THREE_DAYS", label: "3일" },
  { value: "WEEK", label: "일주일" },
];

/* 글쓰기 폼: 기사 하나를 인용하고, 그 기사의 키워드 라운지 최대 3곳에 올린다. 투표는 선택 */
export default function PostWriteForm({ loungeId, fixedArticle, onCancel, onCreated }: Props) {
  const [articles, setArticles] = useState<LoungeArticle[]>([]);
  const [article, setArticle] = useState<LoungeArticle | null>(fixedArticle ?? null);
  const [candidates, setCandidates] = useState<LoungeTag[] | null>(null);
  const [selected, setSelected] = useState<string[]>(loungeId ? [loungeId] : []);
  const [title, setTitle] = useState("");
  const [content, setContent] = useState("");
  const [withPoll, setWithPoll] = useState(false);
  const [question, setQuestion] = useState("");
  const [options, setOptions] = useState<string[]>(["", ""]);
  const [duration, setDuration] = useState<PollDuration>("WEEK");
  const [pending, setPending] = useState(false);

  useEffect(() => {
    if (!loungeId) return;
    const controller = new AbortController();
    getLoungeArticles(loungeId, controller.signal)
      .then(setArticles)
      .catch((error) => {
        if (!controller.signal.aborted) toastApiError(error);
      });
    return () => controller.abort();
  }, [loungeId]);

  useEffect(() => {
    if (!article) return;
    const controller = new AbortController();
    getLoungesOfArticle(article.id, controller.signal)
      .then((lounges) => {
        setCandidates(lounges);
        setSelected(loungeId ? [loungeId] : lounges.slice(0, 1).map((lounge) => lounge.id));
      })
      .catch((error) => {
        if (!controller.signal.aborted) toastApiError(error);
      });
    return () => controller.abort();
  }, [article, loungeId]);

  const toggleLounge = (id: string) => {
    setSelected((prev) => {
      if (prev.includes(id)) return prev.filter((v) => v !== id);
      if (prev.length >= MAX_LOUNGES) {
        toast.info("라운지는 최대 3곳까지 고를 수 있어요.");
        return prev;
      }
      return [...prev, id];
    });
  };

  const pollValid =
    !withPoll ||
    (question.trim() !== "" &&
      options.every((o) => o.trim() !== "") &&
      new Set(options.map((o) => o.trim())).size === options.length);
  const canSubmit =
    article !== null && selected.length > 0 && title.trim() !== "" && content.trim() !== "" && pollValid && !pending;

  const submit = async () => {
    if (!article || !canSubmit) return;
    setPending(true);
    try {
      const post = await createPost({
        articleId: article.id,
        loungeIds: selected as LoungeTag["id"][],
        title: title.trim(),
        content: content.trim(),
        poll: withPoll ? { question: question.trim(), options: options.map((o) => o.trim()), duration } : null,
      });
      toast.success("글을 올렸어요.");
      onCreated(post);
    } catch (error) {
      toastApiError(error);
    } finally {
      setPending(false);
    }
  };

  return (
    <div className="flex flex-col gap-6 rounded-[16px] border border-gray-200 bg-white p-8">
        <h1 className="text-24-b text-gray-900">라운지 글쓰기</h1>

        <section className="flex flex-col gap-2">
          <h3 className="text-14-sb text-gray-800">① 인용할 기사</h3>
          {article ? (
            <div className="flex items-center justify-between gap-2 rounded-[10px] bg-gray-50 px-3 py-2">
              <span className="text-14-m text-gray-800 truncate">📰 {article.title}</span>
              {!fixedArticle && (
                <button type="button" className="text-12-m text-cyan-600 shrink-0" onClick={() => setArticle(null)}>
                  바꾸기
                </button>
              )}
            </div>
          ) : (
            <ul className="flex max-h-[320px] flex-col gap-1 overflow-y-auto rounded-[10px] border border-gray-200 p-2">
              {articles.map((item) => (
                <li key={item.id}>
                  <button
                    type="button"
                    onClick={() => setArticle(item)}
                    className="w-full rounded-[8px] px-2 py-1.5 text-left text-14-r text-gray-800 hover:bg-cyan-100"
                  >
                    {item.title}
                    <span className="ml-2 text-12-m text-gray-400">{item.source}</span>
                  </button>
                </li>
              ))}
              {articles.length === 0 && (
                <li className="px-2 py-3 text-14-r text-gray-400">이 라운지에 연결된 기사가 아직 없어요.</li>
              )}
            </ul>
          )}
        </section>

        {article && (
          <section className="flex flex-col gap-2">
            <h3 className="text-14-sb text-gray-800">② 올릴 라운지 (최대 3곳)</h3>
            <div className="flex flex-wrap gap-2">
              {candidates?.length === 0 && (
                <span className="text-14-r text-gray-400">이 기사와 연결된 라운지가 아직 없어요.</span>
              )}
              {candidates?.map((lounge) => {
                const on = selected.includes(lounge.id);
                return (
                  <button
                    key={lounge.id}
                    type="button"
                    onClick={() => toggleLounge(lounge.id)}
                    className={`rounded-full border px-3 py-1 text-14-m transition ${
                      on ? "border-cyan-500 bg-cyan-100 text-cyan-700" : "border-gray-200 text-gray-600"
                    }`}
                  >
                    #{lounge.name}
                  </button>
                );
              })}
            </div>
          </section>
        )}

        <section className="flex flex-col gap-2">
          <h3 className="text-14-sb text-gray-800">③ 제목 · 내용</h3>
          <input
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            maxLength={100}
            placeholder="제목 (100자 이내)"
            className="h-[44px] rounded-[10px] border border-gray-200 px-3 text-14-r"
          />
          <textarea
            value={content}
            onChange={(e) => setContent(e.target.value)}
            maxLength={2000}
            rows={12}
            placeholder="내용 (2,000자 이내)"
            className="rounded-[10px] border border-gray-200 px-3 py-2 text-14-r"
          />
        </section>

        <section className="flex flex-col gap-2">
          <label className="flex items-center gap-2 text-14-sb text-gray-800">
            <input type="checkbox" checked={withPoll} onChange={(e) => setWithPoll(e.target.checked)} />④ 투표 붙이기
          </label>
          {withPoll && (
            <div className="flex flex-col gap-2 rounded-[10px] bg-gray-50 p-3">
              <input
                value={question}
                onChange={(e) => setQuestion(e.target.value)}
                maxLength={100}
                placeholder="질문"
                className="h-[40px] rounded-[8px] border border-gray-200 bg-white px-3 text-14-r"
              />
              {options.map((option, index) => (
                <div key={index} className="flex gap-2">
                  <input
                    value={option}
                    onChange={(e) => setOptions((prev) => prev.map((v, i) => (i === index ? e.target.value : v)))}
                    maxLength={50}
                    placeholder={`선택지 ${index + 1}`}
                    className="h-[40px] flex-1 rounded-[8px] border border-gray-200 bg-white px-3 text-14-r"
                  />
                  {options.length > 2 && (
                    <button
                      type="button"
                      className="text-12-m text-gray-500"
                      onClick={() => setOptions((prev) => prev.filter((_, i) => i !== index))}
                    >
                      삭제
                    </button>
                  )}
                </div>
              ))}
              <div className="flex items-center justify-between">
                {options.length < 5 ? (
                  <button
                    type="button"
                    className="text-12-sb text-cyan-600"
                    onClick={() => setOptions((prev) => [...prev, ""])}
                  >
                    + 선택지 추가
                  </button>
                ) : (
                  <span />
                )}
                <div className="flex gap-1">
                  {DURATIONS.map((d) => (
                    <button
                      key={d.value}
                      type="button"
                      onClick={() => setDuration(d.value)}
                      className={`rounded-full px-3 py-1 text-12-m ${
                        duration === d.value ? "bg-cyan-500 text-white" : "bg-white text-gray-600"
                      }`}
                    >
                      {d.label}
                    </button>
                  ))}
                </div>
              </div>
            </div>
          )}
        </section>

        <div className="flex justify-end gap-2">
          <Button size="sm" variant="secondary" className="w-[100px]" onClick={onCancel}>
            취소
          </Button>
          <Button size="sm" className="w-[100px]" disabled={!canSubmit} onClick={() => void submit()}>
            등록
          </Button>
        </div>
    </div>
  );
}
