import { login, logout as logoutApi, signUp } from "@/api/users";
import { accessToken } from "@/features/auth/utils/accessToken";
import { authSession } from "@/features/auth/utils/authSession";
import { normalizeError } from "@/shared/lib/normalizeError";
import type * as T from "@/api/users/types";

// 로그인 및 세션 저장
export async function loginAndStore(body: T.LoginBody) {
  try {
    // Access Token은 메모리에만 두고, sessionStorage에는 사용자 정보만 저장한다
    const { accessToken: token, ...user } = await login(body);
    accessToken.set(token);
    authSession.write(user);
    return user;
  } catch (error) {
    throw normalizeError(error);
  }
}

// 회원가입 액션
export async function signUpAction(body: T.SignUpBody) {
  try {
    await signUp(body);
  } catch (error) {
    throw normalizeError(error);
  }
}

// 로그아웃: 서버의 Refresh Token 폐기(쿠키 삭제) 후 토큰·세션 클리어
export async function logout() {
  try {
    await logoutApi();
  } catch {
    // 서버 호출이 실패해도 화면에서는 로그아웃 처리한다
  } finally {
    accessToken.clear();
    authSession.clear();
  }
}
