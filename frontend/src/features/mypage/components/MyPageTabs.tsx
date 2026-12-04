import { Link, useSearchParams } from "react-router";

const TABS = [
  { id: "saved", label: "저장한 기사" },
  { id: "interests", label: "내가 만든 관심사" },
  { id: "account", label: "계정 정보" },
];

export default function MyPageTabs() {
  const [sp] = useSearchParams();
  const current = sp.get("tab");
  const active = TABS.some((tab) => tab.id === current)
      ? current
      : "saved";

  return (
      <nav aria-label="마이페이지 탭" className="w-[895px] min-h-[66px]">
        <div className="grid grid-cols-3 gap-2 rounded-lg bg-gray-100 p-2">
          {TABS.map((tab) => (
              <Link
                  key={tab.id}
                  to={`/mypage?tab=${tab.id}`}
                  aria-current={active === tab.id ? "page" : undefined}
                  className={[
                    "inline-flex justify-center w-full rounded-lg py-3 transition",
                    "text-16-m",
                    active === tab.id
                        ? "bg-white text-black text-16-sb"
                        : "text-gray-500 hover:bg-gray-200",
                  ].join(" ")}
              >
                {tab.label}
              </Link>
          ))}
        </div>
      </nav>
  );
}