import { useCallback, useEffect, useRef, useState } from "react";
import { toast } from "react-toastify";
import { deleteInterest, getCreatedInterests, updateInterest } from "@/api/interests";
import type { InterestListItem as MyInterest } from "@/api/interests/types";
import { useAuthInfo } from "@/features/auth/hooks/useAuthInfo";
import { authSession } from "@/features/auth/utils/authSession";
import { AUTH_CHANGE } from "@/shared/constants/events";
import { normalizeError } from "@/shared/lib/normalizeError";
import Button from "@/shared/components/button/Button";
import EmptyState from "@/shared/components/EmptyState";
import type { InterestId, UserId } from "@/types/ids";

type InterestSession = {
  userId: NonNullable<UserId>;
  active: boolean;
  busy: boolean;
  controller: AbortController;
};

export default function MyInterestList() {
  const { userId } = useAuthInfo();
  const [result, setResult] = useState<{ userId: UserId; interests: MyInterest[] }>({
    userId,
    interests: [],
  });
  const [isLoading, setIsLoading] = useState(true);
  const [isPending, setIsPending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [reloadVersion, setReloadVersion] = useState(0);
  const sessionRef = useRef<InterestSession | null>(null);

  const [searchKeyword, setSearchKeyword] = useState("");
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editingKeywords, setEditingKeywords] = useState<string[]>([]);
  const [newKeyword, setNewKeyword] = useState("");

  const isCurrentSession = useCallback((session: InterestSession) => (
    session.active && sessionRef.current === session && authSession.read()?.id === session.userId
  ), []);

  useEffect(() => {
    if (!userId) {
      setResult({ userId, interests: [] });
      setIsLoading(false);
      return;
    }

    const session: InterestSession = {
      userId,
      active: true,
      busy: false,
      controller: new AbortController(),
    };
    sessionRef.current = session;
    setResult((prev) => prev.userId === userId ? prev : { userId, interests: [] });
    setIsLoading(true);
    setIsPending(false);
    setError(null);

    const handleAuthChange = () => {
      if (authSession.read()?.id === session.userId) return;
      session.active = false;
      session.controller.abort();
      setResult({ userId: null, interests: [] });
      setEditingId(null);
      setEditingKeywords([]);
      setNewKeyword("");
      setError(null);
      setIsPending(false);
      setReloadVersion((prev) => prev + 1);
    };
    window.addEventListener(AUTH_CHANGE, handleAuthChange);

    const load = async () => {
      try {
        const interests = await getCreatedInterests(session.controller.signal);
        if (isCurrentSession(session)) setResult({ userId, interests });
      } catch (error) {
        if (isCurrentSession(session) && !session.controller.signal.aborted) {
          setError(normalizeError(error).message);
        }
      } finally {
        if (isCurrentSession(session)) setIsLoading(false);
      }
    };
    void load();

    return () => {
      session.active = false;
      session.controller.abort();
      window.removeEventListener(AUTH_CHANGE, handleAuthChange);
    };
  }, [userId, reloadVersion, isCurrentSession]);

  const interests = result.userId === userId && authSession.read()?.id === userId
    ? result.interests : [];
  const isBusy = isLoading || isPending;

  async function mutateInterest<T>(
    request: (signal: AbortSignal) => Promise<T>,
    apply: (value: T) => void,
  ) {
    const session = sessionRef.current;
    if (!session || !isCurrentSession(session) || session.busy || isLoading) return false;
    session.busy = true;
    setIsPending(true);
    setError(null);
    try {
      const value = await request(session.controller.signal);
      if (!isCurrentSession(session)) return false;
      apply(value);
      return true;
    } catch (error) {
      if (isCurrentSession(session) && !session.controller.signal.aborted) {
        setError(normalizeError(error).message);
      }
      return false;
    } finally {
      if (isCurrentSession(session)) {
        session.busy = false;
        setIsPending(false);
      }
    }
  }

  // 관심사 검색
  const keyword = searchKeyword.trim().toLowerCase();
  const filteredInterests = interests.filter(
    (interest) => interest.name.toLowerCase().includes(keyword)
      || interest.keywords.some((item) => item.toLowerCase().includes(keyword)),
  );

  const handleEdit = (interest: MyInterest) => {
    if (isBusy) return;
    setEditingId(interest.id);
    setEditingKeywords([...interest.keywords]);
    setNewKeyword("");
  };

  const handleAddKeyword = () => {
    if (isBusy) return;
    const value = newKeyword.trim();
    if (!value) return;
    if (editingKeywords.some((item) => item.toLowerCase() === value.toLowerCase())) {
      toast.warning("이미 등록된 키워드입니다.");
      return;
    }
    setEditingKeywords((prev) => [...prev, value]);
    setNewKeyword("");
  };

  const handleRemoveKeyword = (keyword: string) => {
    if (isBusy) return;
    setEditingKeywords((prev) => prev.filter((item) => item !== keyword));
  };

  const handleCancelEdit = () => {
    setEditingId(null);
    setEditingKeywords([]);
    setNewKeyword("");
  };

  const handleSave = async (interestId: InterestId) => {
    if (isBusy) return;
    if (editingKeywords.length === 0) {
      toast.warning("키워드를 하나 이상 등록해주세요.");
      return;
    }
    if (newKeyword.trim()) {
      toast.warning("입력한 키워드를 먼저 추가해주세요.");
      return;
    }

    const success = await mutateInterest(
      (signal) => updateInterest(interestId, { keywords: [...editingKeywords] }, signal),
      (updated) => setResult((prev) => ({
        ...prev,
        interests: prev.interests.map((interest) => interest.id === updated.id ? updated : interest),
      })),
    );
    if (success) {
      handleCancelEdit();
      toast.success("관심사가 수정되었습니다.");
    }
  };

  const handleDelete = async (interest: MyInterest) => {
    if (isBusy) return;
    const confirmed = window.confirm(
      '"' + interest.name + '" 관심사를 삭제하시겠습니까?\n현재 구독자: ' + interest.subscriberCount + "명",
    );
    if (!confirmed) return;

    const success = await mutateInterest(
      (signal) => deleteInterest(interest.id, signal),
      () => setResult((prev) => ({
        ...prev,
        interests: prev.interests.filter((item) => item.id !== interest.id),
      })),
    );
    if (success) {
      if (editingId === interest.id) handleCancelEdit();
      toast.success("관심사가 삭제되었습니다.");
    }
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

        {isLoading && <p role="status" className="text-14-r text-gray-400">관심사를 불러오는 중입니다.</p>}
        {error && (
            <div role="alert" className="text-14-r text-red-500">
              <p>{error}</p>
              <button type="button" disabled={isBusy} className="mt-2 text-cyan-500"
                      onClick={() => setReloadVersion((prev) => prev + 1)}>다시 불러오기</button>
            </div>
        )}

        {/* 검색 결과 */}
        {searchKeyword.trim() && (
            <div className="text-14-r text-gray-400">
              검색 결과 {filteredInterests.length}개
            </div>
        )}

        {/* 빈 화면 */}
        {!isLoading && !error && filteredInterests.length === 0 ? (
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
                                        disabled={isBusy}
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
                                  disabled={isBusy}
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
                                  disabled={isBusy || !newKeyword.trim()}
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
                                  disabled={isBusy}
                                  className="w-[80px]"
                                  onClick={handleCancelEdit}
                              >
                                취소
                              </Button>

                              <Button
                                  type="button"
                                  size="sm"
                                  className="w-[100px]"
                                  onClick={async () => { await handleSave(interest.id); }}
                                  disabled={isBusy || editingKeywords.length === 0}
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
                                  disabled={isBusy}
                                  className="text-14-m text-cyan-500 hover:text-cyan-600"
                                  onClick={() => handleEdit(interest)}
                              >
                                수정
                              </button>
                          )}

                          <button
                              type="button"
                              disabled={isBusy}
                              className="text-14-m text-red-500 hover:text-red-600"
                              onClick={async () => { await handleDelete(interest); }}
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
