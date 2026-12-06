import { useState } from "react";
import { votePoll } from "@/api/lounges";
import type { Poll } from "@/api/lounges/types";
import { toastApiError } from "@/shared/utils/toastApiError";

type Props = {
  postId: string;
  poll: Poll;
  onChange: (poll: Poll) => void;
};

/* 투표: 한 사람 한 표. 투표했거나 마감되면 결과(득표율)를 보여 준다. */
export default function PollView({ postId, poll, onChange }: Props) {
  const [pending, setPending] = useState(false);
  const showResult = poll.closed || poll.myOptionId !== null;

  const vote = async (optionId: string) => {
    if (pending || showResult) return;
    setPending(true);
    try {
      onChange(await votePoll(postId, optionId));
    } catch (error) {
      toastApiError(error);
    } finally {
      setPending(false);
    }
  };

  return (
    <section className="flex flex-col gap-3 rounded-[12px] border border-gray-200 bg-white p-5">
      <div className="flex items-center gap-2">
        <span className="text-16-sb text-gray-900">🗳 {poll.question}</span>
        {poll.split && poll.totalVotes > 0 && (
          <span className="rounded-full bg-orange/10 px-2 py-0.5 text-12-sb text-orange">의견 갈림</span>
        )}
      </div>
      <ul className="flex flex-col gap-2">
        {poll.options.map((option) => {
          const mine = poll.myOptionId === option.id;
          return (
            <li key={option.id}>
              <button
                type="button"
                disabled={showResult || pending}
                onClick={() => void vote(option.id)}
                className={`relative w-full overflow-hidden rounded-[10px] border px-4 py-3 text-left text-14-m transition
                  ${mine ? "border-cyan-500" : "border-gray-200"}
                  ${showResult ? "cursor-default" : "hover:border-cyan-400"}`}
              >
                {showResult && (
                  <span
                    aria-hidden="true"
                    className={`absolute inset-y-0 left-0 ${mine ? "bg-cyan-100" : "bg-gray-100"}`}
                    style={{ width: `${option.percent}%` }}
                  />
                )}
                <span className="relative flex justify-between gap-2">
                  <span className={mine ? "text-cyan-700" : "text-gray-800"}>
                    {option.content}
                    {mine && " ✓"}
                  </span>
                  {showResult && <span className="text-gray-600">{option.percent}%</span>}
                </span>
              </button>
            </li>
          );
        })}
      </ul>
      <p className="text-12-m text-gray-500">
        {poll.totalVotes}명 참여 · {poll.closed ? "마감됨" : `${new Date(poll.endsAt).toLocaleString("ko-KR")} 마감`}
      </p>
    </section>
  );
}
