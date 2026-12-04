import { Link, useSearchParams } from "react-router";

const tabs = [
  {
    id: "saved",
    label: "저장한 기사",
  },
  {
    id: "interests",
    label: "내가 만든 관심사",
  },
  {
    id: "memos",
    label: "메모 모아보기",
  },
];

export default function MyPageTabs() {
  const [searchParams] = useSearchParams();

  const current = searchParams.get("tab");

  const currentTab =
      current === "interests" || current === "memos"
          ? current
          : "saved";

  return (
      <div className="flex w-full bg-gray-100 rounded-xl p-1 gap-1">
        {tabs.map((tab) => (
            <Link
                key={tab.id}
                to={`/mypage?tab=${tab.id}`}
                className={`flex-1 py-3 text-center text-16-m rounded-lg transition ${
                    currentTab === tab.id
                        ? "bg-white text-cyan-500 shadow-sm"
                        : "text-gray-500 hover:text-gray-900"
                }`}
            >
              {tab.label}
            </Link>
        ))}
      </div>
  );
}