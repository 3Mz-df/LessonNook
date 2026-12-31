import type { CustomRoute } from '@elegant-router/types';
import { layouts, views } from '../elegant/imports';
import { getRoutePath, transformElegantRoutesToVueRoutes } from '../elegant/transform';

export const ROOT_ROUTE: CustomRoute = {
  name: 'root',
  path: '/',
  redirect: getRoutePath(import.meta.env.VITE_ROUTE_HOME) || '/home',
  meta: {
    title: 'root',
    constant: true
  }
};

const NOT_FOUND_ROUTE: CustomRoute = {
  name: 'not-found',
  path: '/:pathMatch(.*)*',
  component: 'layout.blank$view.404',
  meta: {
    title: 'not-found',
    constant: true
  }
};

/** builtin routes, it must be constant and setup in vue-router */
const builtinRoutes: CustomRoute[] = [ROOT_ROUTE, NOT_FOUND_ROUTE];

/** create builtin vue routes */
export function createBuiltinVueRoutes() {
  const routes = transformElegantRoutesToVueRoutes(builtinRoutes, layouts, views);

  return [
    ...routes,
    {
      name: 'shop',
      path: '/shop/:id?',
      component: () => import('@/pages/catalog/index.vue'),
      meta: { title: '课程套餐', constant: true }
    },
    {
      name: 'catalog-course',
      path: '/courses/:courseId?',
      component: () => import('@/pages/catalog/course-page.vue'),
      meta: { title: '公开课程', constant: true }
    },
    {
      name: 'catalog-creator',
      path: '/creators/:creatorId',
      component: () => import('@/pages/catalog/course-page.vue'),
      meta: { title: '作者主页', constant: true }
    },
    {
      name: 'learning',
      path: '/learning/:courseId?',
      component: () => import('@/pages/learning/index.vue'),
      meta: { title: '我的课程', roles: ['LEARNER', 'CREATOR'], hideInTab: true }
    }
  ];
}
