import { request } from '../request';
import type { RequestResult } from '../request/eams';
import { fetchCurrentUser } from './user';

export type LoginMode = 'user' | 'admin';

export function fetchRegister(username: string, password: string) {
  return request<void>({ url: '/system/user/register', method: 'post', data: { username, password } });
}

/** 后端返回 JWT 字符串，将它转换成登录状态使用的对象。 */
export async function fetchLogin(
  username: string,
  password: string,
  mode: LoginMode
): Promise<RequestResult<Api.Auth.LoginToken>> {
  const url = mode === 'admin' ? '/system/user/admin-login' : '/system/user/login';
  const result = await request<string>({ url, method: 'post', data: { username, password } });
  if (result.error !== null) return result;
  return { data: { token: result.data }, error: null };
}

/** 根据后端保存的平台角色生成账号菜单权限。 */
export async function fetchGetUserInfo(): Promise<RequestResult<Api.Auth.UserInfo>> {
  const result = await fetchCurrentUser();
  if (result.error !== null) return result;
  if (!result.data) return { data: null, error: '当前用户不存在，请重新登录' };

  return {
    data: {
      userId: String(result.data.id),
      userName: result.data.username,
      roles: [result.data.platformRole],
      buttons: []
    },
    error: null
  };
}
