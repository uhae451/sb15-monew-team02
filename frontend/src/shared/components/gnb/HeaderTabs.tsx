import HeaderTabButton from "@/shared/components/gnb/HeaderTabButton";

export default function HeaderTabs() {
  return (
      <nav
          aria-label="GNB tabs"
          className="flex items-center justify-center md:gap-2 gap-1 h-[40px] whitespace-nowrap"
      >
        <HeaderTabButton variant="articles" />
        <HeaderTabButton variant="interests" />
        <HeaderTabButton variant="lounges" />
        <HeaderTabButton variant="activities" />
        <HeaderTabButton variant="mypage" />
      </nav>
  );
}