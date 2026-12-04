import axios from "axios";
import type { AxiosError, InternalAxiosRequestConfig } from "axios";
import type { AuthResponse } from "@/api/users/types";
import { accessToken } from "@/features/auth/utils/accessToken";
import { authSession } from "@/features/auth/utils/authSession";

export const http = axios.create({
  baseURL: "/api",
  headers: { "Content-Type": "application/json" },
  paramsSerializer: {
    indexes: null,
  },
});

/* JWT 인증 (#70)
 - 요청마다 메모리의 Access Token을 Authorization: Bearer 헤더로 붙인다.
 - 401이면 Refresh Token 쿠키로 재발급(/users/refresh)받아 원래 요청을 한 번 다시 보낸다.
 - 재발급도 실패하면(만료·폐기) 세션을 비워 RequireAuth가 로그인 화면으로 보내게 한다.
 */

// 토큰 없이 호출하는 인증 API: 여기서 난 401은 재발급 대상이 아니다
const AUTH_URLS = ["/users/login", "/users/refresh", "/users/logout"];

type RetryConfig = InternalAxiosRequestConfig & { _retried?: boolean };

const bearer = (token: string) => `Bearer ${token}`;

http.interceptors.request.use((cfg) => {
  const token = accessToken.get();
  if (token) {
    cfg.headers.Authorization = bearer(token);
  }
  return cfg;
});

// 동시에 여러 요청이 401을 받아도 재발급 요청은 한 번만 보낸다
// (Refresh Token은 한 번 쓰면 폐기되므로, 같은 토큰으로 두 번 보내면 재사용으로 감지되어 로그인이 모두 끊긴다)
let refreshing: Promise<string> | null = null;

function refreshAccessToken(): Promise<string> {
  refreshing ??= http
    .post<AuthResponse>("/users/refresh")
    .then(({ data }) => {
      const { accessToken: token, ...user } = data;
      accessToken.set(token);
      authSession.write(user);
      return token;
    })
    .finally(() => {
      refreshing = null;
    });
  return refreshing;
}

http.interceptors.response.use(
  (res) => res,
  async (error: AxiosError) => {
    const original = error.config as RetryConfig | undefined;
    if (
      error.response?.status !== 401 ||
      !original ||
      original._retried ||
      AUTH_URLS.includes(original.url ?? "")
    ) {
      return Promise.reject(error);
    }
    original._retried = true;

    // 이 요청을 보낸 뒤 다른 요청이 이미 재발급을 끝냈으면 새 토큰으로 바로 다시 보낸다
    const current = accessToken.get();
    if (current && original.headers.Authorization !== bearer(current)) {
      original.headers.Authorization = bearer(current);
      return http(original);
    }

    try {
      const token = await refreshAccessToken();
      original.headers.Authorization = bearer(token);
      return http(original);
    } catch {
      accessToken.clear();
      authSession.clear();
      return Promise.reject(error);
    }
  },
);

if (import.meta.env.DEV) {
  http.interceptors.request.use((cfg) => {
    console.log(
      `[REQ] ${cfg.method?.toUpperCase()} ${cfg.baseURL}${cfg.url}`,
      cfg.data,
    );
    return cfg;
  });
  http.interceptors.response.use(
    (res) => {
      console.log(`[RES] ${res.status} ${res.config.url}`, res.data);
      return res;
    },
    (err) => {
      console.warn(
        `[ERR] ${err?.response?.status} ${err?.config?.url}`,
        err?.response?.data,
      );
      return Promise.reject(err);
    },
  );
}
