import { useState } from "react";

export default function BookmarkFolderPanel() {
  const [selectedFolder, setSelectedFolder] = useState("all");

  const [folders, setFolders] = useState([
    { id: "all", name: "전체 기사", count: 0 },
    { id: "uncategorized", name: "미분류", count: 0 },
  ]);

  // 폴더 추가 상태
  const [isAdding, setIsAdding] = useState(false);
  const [folderName, setFolderName] = useState("");

  // 폴더 관리 메뉴 상태
  const [openMenuId, setOpenMenuId] = useState<string | null>(null);

  // 폴더 이름 수정 상태
  const [editingFolderId, setEditingFolderId] = useState<string | null>(null);
  const [editingFolderName, setEditingFolderName] = useState("");

  // 폴더 추가
  const handleAddFolder = () => {
    const name = folderName.trim();

    if (!name) return;

    if (folders.some((folder) => folder.name === name)) {
      alert("이미 존재하는 폴더 이름입니다.");
      return;
    }

    const newFolder = {
      id: crypto.randomUUID(),
      name: name,
      count: 0,
    };

    setFolders((prev) => [...prev, newFolder]);
    setSelectedFolder(newFolder.id);
    setFolderName("");
    setIsAdding(false);
  };

  // 폴더 이름 수정
  const handleRenameFolder = (folderId: string) => {
    const name = editingFolderName.trim();

    if (!name) return;

    if (folderId === "all" || folderId === "uncategorized") {
      return;
    }

    if (
        folders.some(
            (folder) => folder.name === name && folder.id !== folderId,
        )
    ) {
      alert("이미 존재하는 폴더 이름입니다.");
      return;
    }

    setFolders((prev) =>
        prev.map((folder) =>
            folder.id === folderId
                ? { ...folder, name }
                : folder,
        ),
    );

    setEditingFolderId(null);
    setEditingFolderName("");
  };

  // 폴더 삭제
  const handleDeleteFolder = (folderId: string) => {
    if (folderId === "all" || folderId === "uncategorized") {
      return;
    }

    setOpenMenuId(null);

    if (!confirm("폴더를 삭제하시겠습니까?")) {
      return;
    }

    setFolders((prev) =>
        prev.filter((folder) => folder.id !== folderId),
    );

    if (selectedFolder === folderId) {
      setSelectedFolder("all");
    }
  };

  return (
      <div className="w-[260px] bg-white rounded-2xl border border-gray-200 p-6">

        {/* 보관함 제목 */}
        <div className="flex items-center justify-between mb-4">
        <span className="text-18-sb text-gray-900">
          내 기사 보관함
        </span>

          {/* 폴더 추가 버튼 */}
          <button
              type="button"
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
                aria-hidden="true"
            >
              <path d="M3 7V5a2 2 0 0 1 2-2h4l3 3h7a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2Z" />
              <path d="M12 10v6M9 13h6" />
            </svg>
          </button>
        </div>

        {/* 폴더 추가 입력창 */}
        {isAdding && (
            <form
                className="flex flex-col gap-2 mb-4"
                onSubmit={(e) => {
                  e.preventDefault();
                  handleAddFolder();
                }}
            >
              <input
                  type="text"
                  placeholder="폴더 이름 입력"
                  value={folderName}
                  onChange={(e) => setFolderName(e.target.value)}
                  className="w-full border border-gray-200 rounded-lg px-3 py-2 text-14-r"
                  maxLength={30}
                  autoFocus
              />

              <div className="flex justify-end gap-2">
                <button
                    type="button"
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
                    disabled={!folderName.trim()}
                    className="px-3 py-2 rounded-lg bg-cyan-500 text-white text-14-m disabled:bg-gray-200"
                >
                  추가
                </button>
              </div>
            </form>
        )}

        <div className="border-t border-gray-200 pt-4">

          {/* 폴더 목록 */}
          <div className="flex flex-col gap-2">
            {folders.map((folder) => (
                <div key={folder.id}>

                  {/* 폴더 이름 수정 입력창 */}
                  {editingFolderId === folder.id ? (
                      <form
                          className="flex flex-col gap-2"
                          onSubmit={(e) => {
                            e.preventDefault();
                            handleRenameFolder(folder.id);
                          }}
                      >
                        <input
                            type="text"
                            value={editingFolderName}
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
                              disabled={!editingFolderName.trim()}
                              className="px-3 py-2 rounded-lg bg-cyan-500 text-white text-14-m disabled:bg-gray-200"
                          >
                            저장
                          </button>
                        </div>
                      </form>
                  ) : (
                      <div
                          className={`flex items-center rounded-lg ${
                              selectedFolder === folder.id
                                  ? "bg-cyan-100 text-cyan-700"
                                  : "text-gray-500 hover:bg-gray-100"
                          }`}
                      >

                        {/* 폴더 선택 버튼 */}
                        <button
                            type="button"
                            onClick={() => {
                              setSelectedFolder(folder.id);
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
                                aria-hidden="true"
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

                        {/* 사용자 생성 폴더 관리 메뉴 */}
                        {folder.id !== "all" &&
                            folder.id !== "uncategorized" && (
                                <div className="relative shrink-0">

                                  {/* 세로 점 3개 버튼 */}
                                  <button
                                      type="button"
                                      aria-label={`${folder.name} 관리`}
                                      aria-expanded={openMenuId === folder.id}
                                      className="pr-3 text-gray-400 hover:text-cyan-500"
                                      onClick={() =>
                                          setOpenMenuId((prev) =>
                                              prev === folder.id
                                                  ? null
                                                  : folder.id,
                                          )
                                      }
                                  >
                                    <svg
                                        width="18"
                                        height="18"
                                        viewBox="0 0 24 24"
                                        fill="currentColor"
                                        aria-hidden="true"
                                    >
                                      <circle cx="12" cy="5" r="1.5" />
                                      <circle cx="12" cy="12" r="1.5" />
                                      <circle cx="12" cy="19" r="1.5" />
                                    </svg>
                                  </button>

                                  {/* 이름 수정 및 삭제 드롭다운 */}
                                  {openMenuId === folder.id && (
                                      <div className="absolute right-0 top-full mt-1 z-20 w-[120px] bg-white border border-gray-200 rounded-lg shadow-md py-1">

                                        <button
                                            type="button"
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
                                            className="w-full px-4 py-2 text-left text-14-m text-red-500 hover:bg-gray-100"
                                            onClick={() =>
                                                handleDeleteFolder(folder.id)
                                            }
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