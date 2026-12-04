import { useState } from "react";
import { toast } from "react-toastify";
import Button from "@/shared/components/button/Button";
import EmptyState from "@/shared/components/EmptyState";

type MyInterest = {
  id: string;
  name: string;
  keywords: string[];
  subscriberCount: number;
};

// 프론트엔드 테스트용 임시 데이터
// 추후 백엔드 API 조회 결과로 교체
const MOCK_INTERESTS: MyInterest[] = [
  {
    id: "1",
    name: "백엔드 개발",
    keywords: ["Java", "Spring Boot", "PostgreSQL"],
    subscriberCount: 12,
  },
  {
    id: "2",
    name: "인공지능",
    keywords: ["AI", "LLM", "ChatGPT"],
    subscriberCount: 8,
  },
  {
    id: "3",
    name: "클라우드 컴퓨팅",
    keywords: ["AWS", "Docker", "ECS"],
    subscriberCount: 5,
  },
];

export default function MyInterestList() {
  const [interests, setInterests] =
      useState<MyInterest[]>(MOCK_INTERESTS);

  const [searchKeyword, setSearchKeyword] = useState("");

  const [editingId, setEditingId] =
      useState<string | null>(null);

  const [editingKeywords, setEditingKeywords] =
      useState<string[]>([]);

  const [newKeyword, setNewKeyword] = useState("");

  // 관심사 검색
  const keyword = searchKeyword.trim().toLowerCase();

  const filteredInterests = interests.filter(
      (interest) =>
          interest.name.toLowerCase().includes(keyword) ||
          interest.keywords.some((item) =>
              item.toLowerCase().includes(keyword),
          ),
  );

  // 관심사 수정 시작
  const handleEdit = (interest: MyInterest) => {
    setEditingId(interest.id);
    setEditingKeywords([...interest.keywords]);
    setNewKeyword("");
  };

  // 키워드 추가
  const handleAddKeyword = () => {
    const value = newKeyword.trim();

    if (!value) return;

    if (
        editingKeywords.some(
            (item) =>
                item.toLowerCase() === value.toLowerCase(),
        )
    ) {
      toast.warning("이미 등록된 키워드입니다.");
      return;
    }

    setEditingKeywords((prev) => [...prev, value]);
    setNewKeyword("");
  };

  // 키워드 제거
  const handleRemoveKeyword = (keyword: string) => {
    setEditingKeywords((prev) =>
        prev.filter((item) => item !== keyword),
    );
  };

  // 관심사 수정 취소
  const handleCancelEdit = () => {
    setEditingId(null);
    setEditingKeywords([]);
    setNewKeyword("");
  };

  // 관심사 수정 저장
  const handleSave = (interestId: string) => {
    if (editingKeywords.length === 0) {
      toast.warning("키워드를 하나 이상 등록해주세요.");
      return;
    }

    if (newKeyword.trim()) {
      toast.warning("입력한 키워드를 먼저 추가해주세요.");
      return;
    }

    setInterests((prev) =>
        prev.map((interest) =>
            interest.id === interestId
                ? {
                  ...interest,
                  keywords: [...editingKeywords],
                }
                : interest,
        ),
    );

    handleCancelEdit();
    toast.success("관심사가 수정되었습니다.");
  };

  // 관심사 삭제
  const handleDelete = (interest: MyInterest) => {
    const confirmed = window.confirm(
        `"${interest.name}" 관심사를 삭제하시겠습니까?\n현재 구독자: ${interest.subscriberCount}명`,
    );

    if (!confirmed) return;

    setInterests((prev) =>
        prev.filter((item) => item.id !== interest.id),
    );

    if (editingId === interest.id) {
      handleCancelEdit();
    }

    toast.success("관심사가 삭제되었습니다.");
  };

  return (
      <div className="flex flex-col gap-4 w-full pt-4">

        {/* 관심사 개수 및 검색 */}
        <div className="flex items-center justify-between gap-4">

          <div className="flex items-center gap-2">
          <span className="text-18-sb text-gray-900">
            내가 만든 관심사
          </span>

            <span className="text-18-sb text-cyan-500">
            {interests.length}개
          </span>
          </div>

          {/* 검색창 */}
          <div className="flex items-center gap-2 bg-white border border-gray-200 rounded-lg px-3 py-2">

            <svg
                width="20"
                height="20"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="1.8"
                strokeLinecap="round"
                className="text-gray-400"
                aria-hidden="true"
            >
              <circle cx="11" cy="11" r="7" />
              <path d="m16 16 4 4" />
            </svg>

            <input
                type="text"
                placeholder="관심사 검색"
                aria-label="관심사 검색"
                value={searchKeyword}
                onChange={(e) =>
                    setSearchKeyword(e.target.value)
                }
                className="w-[180px] outline-none text-14-r bg-transparent"
            />

            {searchKeyword && (
                <button
                    type="button"
                    aria-label="검색어 초기화"
                    className="text-gray-400 hover:text-gray-700"
                    onClick={() => setSearchKeyword("")}
                >
                  ×
                </button>
            )}
          </div>
        </div>

        {/* 검색 결과 */}
        {searchKeyword.trim() && (
            <div className="text-14-r text-gray-400">
              검색 결과 {filteredInterests.length}개
            </div>
        )}

        {/* 빈 화면 */}
        {filteredInterests.length === 0 ? (
            <div className="min-h-[500px]">
              <EmptyState
                  message={
                    searchKeyword.trim()
                        ? "검색 결과가 없습니다."
                        : "아직 생성한 관심사가 없습니다."
                  }
              />
            </div>
        ) : (
            <ul className="flex flex-col gap-4">

              {filteredInterests.map((interest) => {
                const isEditing = editingId === interest.id;

                return (
                    <li
                        key={interest.id}
                        className="bg-white border border-gray-200 rounded-2xl p-6"
                    >

                      {/* 관심사 제목 */}
                      <div className="flex items-center justify-between mb-4">
                  <span className="text-20-b text-gray-900">
                    {interest.name}
                  </span>
                      </div>

                      {/* 키워드 수정 영역 */}
                      {isEditing ? (
                          <div className="bg-gray-100 rounded-xl p-4">

                            <div className="text-14-m text-gray-700 mb-3">
                              관심사 키워드 수정
                            </div>

                            {/* 기존 키워드 */}
                            <div className="flex flex-wrap gap-2 mb-4">

                              {editingKeywords.map((keyword) => (
                                  <div
                                      key={keyword}
                                      className="flex items-center gap-2 bg-cyan-100 text-cyan-700 rounded-lg px-3 py-2 text-14-m"
                                  >
                                    <span>{keyword}</span>

                                    <button
                                        type="button"
                                        aria-label={`${keyword} 제거`}
                                        onClick={() =>
                                            handleRemoveKeyword(keyword)
                                        }
                                        className="hover:text-red-500"
                                    >
                                      ×
                                    </button>
                                  </div>
                              ))}
                            </div>

                            {/* 새로운 키워드 입력 */}
                            <form
                                className="flex items-center gap-2"
                                onSubmit={(e) => {
                                  e.preventDefault();
                                  handleAddKeyword();
                                }}
                            >
                              <input
                                  type="text"
                                  placeholder="새로운 키워드 입력"
                                  aria-label="새로운 키워드 입력"
                                  value={newKeyword}
                                  onChange={(e) =>
                                      setNewKeyword(e.target.value)
                                  }
                                  className="flex-1 min-w-0 bg-white border border-gray-200 rounded-lg px-3 py-2 text-14-r outline-none focus:border-cyan-500"
                              />

                              <Button
                                  type="submit"
                                  size="sm"
                                  variant="secondary"
                                  className="w-[80px]"
                                  disabled={!newKeyword.trim()}
                              >
                                추가
                              </Button>
                            </form>

                            {/* 수정 저장 및 취소 */}
                            <div className="flex justify-end gap-2 mt-4">

                              <Button
                                  type="button"
                                  size="sm"
                                  variant="secondary"
                                  className="w-[80px]"
                                  onClick={handleCancelEdit}
                              >
                                취소
                              </Button>

                              <Button
                                  type="button"
                                  size="sm"
                                  className="w-[100px]"
                                  onClick={() =>
                                      handleSave(interest.id)
                                  }
                                  disabled={editingKeywords.length === 0}
                              >
                                변경 저장
                              </Button>

                            </div>
                          </div>
                      ) : (

                          /* 등록된 키워드 표시 */
                          <div className="flex flex-wrap gap-2 mb-4">

                            {interest.keywords.map((keyword) => (
                                <span
                                    key={keyword}
                                    className="bg-cyan-50 text-cyan-700 rounded-lg px-3 py-2 text-14-m"
                                >
                        {keyword}
                      </span>
                            ))}

                          </div>
                      )}

                      {/* 구독자 및 관리 버튼 */}
                      <div className="flex items-center justify-between pt-4 mt-4 border-t border-gray-200">

                        <div className="flex items-center gap-2 text-gray-400">

                          <svg
                              width="20"
                              height="20"
                              viewBox="0 0 24 24"
                              fill="none"
                              stroke="currentColor"
                              strokeWidth="1.8"
                              strokeLinecap="round"
                              strokeLinejoin="round"
                              aria-hidden="true"
                          >
                            <circle cx="9" cy="7" r="3" />
                            <path d="M2 20v-2a7 7 0 0 1 14 0v2" />
                            <path d="M16 4a3 3 0 0 1 0 6M17 13a6 6 0 0 1 5 5v2" />
                          </svg>

                          <span className="text-14-r">
                      구독자 {interest.subscriberCount}명
                    </span>

                        </div>

                        <div className="flex items-center gap-4">

                          {!isEditing && (
                              <button
                                  type="button"
                                  className="text-14-m text-cyan-500 hover:text-cyan-600"
                                  onClick={() => handleEdit(interest)}
                              >
                                수정
                              </button>
                          )}

                          <button
                              type="button"
                              className="text-14-m text-red-500 hover:text-red-600"
                              onClick={() => handleDelete(interest)}
                          >
                            삭제
                          </button>

                        </div>
                      </div>
                    </li>
                );
              })}
            </ul>
        )}
      </div>
  );
}