import { useState } from "react";
import { useAuthInfo } from "@/features/auth/hooks/useAuthInfo";
import useSavedArticles, {
  ARTICLE_DRAG_TYPE,
} from "@/features/mypage/hooks/useSavedArticles";

type Props = {
  selectedFolder: string;
  onSelectFolder: (id: string) => void;
  dragOverFolder: string | null;
  onDragOverFolder: (id: string | null) => void;
};

export default function BookmarkFolderPanel({
                                              selectedFolder,
                                              onSelectFolder,
                                              dragOverFolder,
                                              onDragOverFolder,
                                            }: Props) {
  const { userId } = useAuthInfo();

  const {
    savedArticles,
    folders,
    addFolder,
    renameFolder,
    deleteFolder,
    moveSavedArticle,
    isLoading,
    isPending,
    error,
    reload,
  } = useSavedArticles(userId);

  const [isAdding, setIsAdding] = useState(false);
  const [folderName, setFolderName] = useState("");

  const [openMenuId, setOpenMenuId] =
      useState<string | null>(null);

  const [editingFolderId, setEditingFolderId] =
      useState<string | null>(null);

  const [editingFolderName, setEditingFolderName] = useState("");

  // 폴더별 기사 개수 계산
  const folderList = [
    {
      id: "all",
      name: "전체 기사",
      count: savedArticles.length,
    },
    ...folders.map((folder) => ({
      ...folder,
      count: savedArticles.filter(
          (article) => article.folderId === folder.id,
      ).length,
    })),
  ];

  // 폴더 추가
  const handleAddFolder = async () => {
    if (isPending) return;
    const newFolderId = await addFolder(folderName);

    if (!newFolderId) return;

    onSelectFolder(newFolderId);
    setFolderName("");
    setIsAdding(false);
  };

  // 폴더 이름 수정
  const handleRenameFolder = async (folderId: string) => {
    if (isPending || !await renameFolder(folderId, editingFolderName)) return;

    setEditingFolderId(null);
    setEditingFolderName("");
  };

  // 폴더 삭제
  const handleDeleteFolder = async (folderId: string) => {
    if (isPending) return;
    setOpenMenuId(null);

    if (
        !confirm(
            "폴더를 삭제하시겠습니까? 저장한 기사는 유지됩니다.",
        )
    ) {
      return;
    }

    if (!await deleteFolder(folderId)) return;
  };

  return (
      <div className="w-[260px] bg-white rounded-2xl border border-gray-200 p-6">

        {/* 보관함 제목 */}
        <div className="flex items-center justify-between mb-4">
        <span className="text-18-sb text-gray-900">
          내 기사 보관함
        </span>

          <button
              type="button"
              disabled={isPending}
              className="text-cyan-500 hover:text-cyan-600"
              aria-label="폴더 추가"
              onClick={() => {
                setIsAdding(!isAdding);
                setOpenMenuId(null);
                setEditingFolderId(null);
                setEditingFolderName("");
              }}
          >
            <svg
                width="24"
                height="24"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="1.7"
                strokeLinecap="round"
                strokeLinejoin="round"
            >
              <path d="M3 7V5a2 2 0 0 1 2-2h4l3 3h7a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2Z" />
              <path d="M12 10v6M9 13h6" />
            </svg>
          </button>
        </div>

        {isLoading && <p role="status" className="mb-3 text-12-r text-gray-400">보관함을 불러오는 중입니다.</p>}
        {error && (
            <div role="alert" className="mb-3 text-12-r text-red-500">
              <p>{error}</p>
              <button type="button" disabled={isLoading} className="mt-1 text-cyan-500"
                      onClick={async () => { await reload(); }}>다시 불러오기</button>
            </div>
        )}

        {/* 폴더 추가 입력창 */}
        {isAdding && (
            <form
                className="flex flex-col gap-2 mb-4"
                onSubmit={async (e) => {
                  e.preventDefault();
                  await handleAddFolder();
                }}
            >
              <input
                  type="text"
                  placeholder="폴더 이름 입력"
                  value={folderName}
                  disabled={isPending}
                  onChange={(e) => setFolderName(e.target.value)}
                  className="w-full border border-gray-200 rounded-lg px-3 py-2 text-14-r"
                  maxLength={30}
                  autoFocus
              />

              <div className="flex justify-end gap-2">
                <button
                    type="button"
                    disabled={isPending}
                    className="px-3 py-2 text-gray-500 text-14-m"
                    onClick={() => {
                      setIsAdding(false);
                      setFolderName("");
                    }}
                >
                  취소
                </button>

                <button
                    type="submit"
                    disabled={isPending || !folderName.trim()}
                    className="px-3 py-2 rounded-lg bg-cyan-500 text-white text-14-m disabled:bg-gray-200"
                >
                  추가
                </button>
              </div>
            </form>
        )}

        {/* 폴더 목록 */}
        <div className="border-t border-gray-200 pt-4">
          <div className="flex flex-col gap-2">
            {folderList.map((folder) => (
                <div key={folder.id}>

                  {editingFolderId === folder.id ? (
                      <form
                          className="flex flex-col gap-2"
                          onSubmit={async (e) => {
                            e.preventDefault();
                            await handleRenameFolder(folder.id);
                          }}
                      >
                        <input
                            type="text"
                            value={editingFolderName}
                            disabled={isPending}
                            onChange={(e) =>
                                setEditingFolderName(e.target.value)
                            }
                            className="w-full border border-gray-200 rounded-lg px-3 py-2 text-14-r"
                            maxLength={30}
                            autoFocus
                        />

                        <div className="flex justify-end gap-2">
                          <button
                              type="button"
                              disabled={isPending}
                              className="px-3 py-2 text-gray-500 text-14-m"
                              onClick={() => {
                                setEditingFolderId(null);
                                setEditingFolderName("");
                              }}
                          >
                            취소
                          </button>

                          <button
                              type="submit"
                              disabled={isPending || !editingFolderName.trim()}
                              className="px-3 py-2 rounded-lg bg-cyan-500 text-white text-14-m disabled:bg-gray-200"
                          >
                            저장
                          </button>
                        </div>
                      </form>
                  ) : (
                      <div
                          className={`flex items-center rounded-lg transition ${
                              dragOverFolder === folder.id
                                  ? "bg-cyan-100 ring-2 ring-cyan-500"
                                  : selectedFolder === folder.id
                                      ? "bg-cyan-100 text-cyan-700"
                                      : "text-gray-500 hover:bg-gray-100"
                          }`}

                          // 폴더 위에 기사가 올라왔을 때
                          onDragOver={(e) => {
                            if (isPending) return;
                            if (
                                !e.dataTransfer.types.includes(
                                    ARTICLE_DRAG_TYPE,
                                )
                            ) return;

                            e.preventDefault();
                            e.dataTransfer.dropEffect = "move";
                            onDragOverFolder(folder.id);
                          }}

                          // 폴더 영역에서 벗어났을 때
                          onDragLeave={(e) => {
                            if (
                                e.relatedTarget instanceof Node &&
                                e.currentTarget.contains(e.relatedTarget)
                            ) return;

                            onDragOverFolder(null);
                          }}

                          // 폴더에 기사를 내려놓았을 때
                          onDrop={async (e) => {
                            e.preventDefault();
                            onDragOverFolder(null);
                            if (isPending) return;

                            const articleId = e.dataTransfer.getData(
                                ARTICLE_DRAG_TYPE,
                            );

                            if (articleId) {
                              await moveSavedArticle(
                                  articleId,
                                  folder.id === "all" ? null : folder.id,
                              );
                            }
                          }}
                      >

                        {/* 폴더 선택 */}
                        <button
                            type="button"
                            aria-pressed={selectedFolder === folder.id}
                            onClick={() => {
                              onSelectFolder(folder.id);
                              setOpenMenuId(null);
                            }}
                            className="flex flex-1 min-w-0 items-center justify-between px-3 py-3 text-14-m"
                        >
                          <div className="flex items-center gap-2 min-w-0">
                            <svg
                                width="20"
                                height="20"
                                viewBox="0 0 24 24"
                                fill="none"
                                stroke="currentColor"
                                strokeWidth="1.7"
                                strokeLinejoin="round"
                                className="shrink-0"
                            >
                              {folder.id === "all" ? (
                                  <path d="M5 3H19V21L12 16L5 21Z" />
                              ) : (
                                  <path d="M3 7V5h6l3 3h9v13H3Z" />
                              )}
                            </svg>

                            <span className="truncate">
                        {folder.name}
                      </span>
                          </div>

                          <span>{folder.count}</span>
                        </button>

                        {/* 폴더 관리 메뉴 */}
                        {folder.id !== "all" && (
                            <div className="relative shrink-0">
                              <button
                                  type="button"
                                  disabled={isPending}
                                  aria-label={`${folder.name} 관리`}
                                  aria-expanded={openMenuId === folder.id}
                                  className="pr-3 text-gray-400 hover:text-cyan-500"
                                  onClick={() =>
                                      setOpenMenuId((prev) =>
                                          prev === folder.id ? null : folder.id,
                                      )
                                  }
                              >
                                <svg
                                    width="18"
                                    height="18"
                                    viewBox="0 0 24 24"
                                    fill="currentColor"
                                >
                                  <circle cx="12" cy="5" r="1.5" />
                                  <circle cx="12" cy="12" r="1.5" />
                                  <circle cx="12" cy="19" r="1.5" />
                                </svg>
                              </button>

                              {openMenuId === folder.id && (
                                  <div className="absolute right-0 top-full mt-1 z-20 w-[120px] bg-white border border-gray-200 rounded-lg shadow-md py-1">
                                    <button
                                        type="button"
                                        disabled={isPending}
                                        className="w-full px-4 py-2 text-left text-14-m text-gray-700 hover:bg-gray-100"
                                        onClick={() => {
                                          setEditingFolderId(folder.id);
                                          setEditingFolderName(folder.name);
                                          setOpenMenuId(null);
                                          setIsAdding(false);
                                          setFolderName("");
                                        }}
                                    >
                                      이름 수정
                                    </button>

                                    <div className="border-t border-gray-200" />

                                    <button
                                        type="button"
                                        disabled={isPending}
                                        className="w-full px-4 py-2 text-left text-14-m text-red-500 hover:bg-gray-100"
                                        onClick={async () => { await handleDeleteFolder(folder.id); }}
                                    >
                                      삭제
                                    </button>
                                  </div>
                              )}
                            </div>
                        )}
                      </div>
                  )}
                </div>
            ))}
          </div>
        </div>
      </div>
  );
}
