import { http } from "@/shared/lib/http";
import type * as T from "@/api/users/types";
import type { UserId } from "@/types/ids";

/* 회원가입 */
export async function signUp(body: T.SignUpBody): Promise<T.User> {
  const { data } = await http.post<T.User>("/users", body);
  return data;
}

/* 로그인 */
export async function login(body: T.LoginBody): Promise<T.AuthResponse> {
  const { data } = await http.post<T.AuthResponse>("/users/login", body);
  return data;
}

/* 로그아웃 (서버의 Refresh Token 폐기 + 쿠키 삭제) */
export async function logout(): Promise<void> {
  await http.post<void>("/users/logout");
}

/* 사용자 정보 수정 */
export async function updateUser(
  userId: UserId,
  body: T.UpdateUserBody,
): Promise<T.User> {
  const { data } = await http.patch<T.User>(`/users/${userId}`, body);
  return data;
}

/* 프로필 이미지 업로드·교체 (#86): multipart의 image 파트로 보낸다
 - http 기본 Content-Type(application/json)을 그대로 두면 axios가 FormData를 JSON으로 바꿔 버린다.
 - multipart/form-data로 지정하면 axios가 헤더를 지우고, 브라우저가 boundary를 붙여 보낸다.
 */
export async function uploadProfileImage(
  userId: UserId,
  file: File,
): Promise<T.User> {
  const form = new FormData();
  form.append("image", file);
  const { data } = await http.put<T.User>(
    `/users/${userId}/profile-image`,
    form,
    { headers: { "Content-Type": "multipart/form-data" } },
  );
  return data;
}

/* 프로필 이미지 삭제 (#86) */
export async function deleteProfileImage(userId: UserId): Promise<void> {
  await http.delete<void>(`/users/${userId}/profile-image`);
}

/* 사용자 논리 삭제 */
export async function deleteUser(userId: UserId): Promise<void> {
  await http.delete<void>(`/users/${userId}`);
}

/* 사용자 물리 삭제 */
export async function hardDeleteUser(userId: UserId): Promise<void> {
  await http.delete<void>(`/users/${userId}/hard`);
}
