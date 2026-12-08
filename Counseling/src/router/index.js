import { createRouter, createWebHistory } from 'vue-router'
import BackendLayout from '@/components/BackendLayout.vue'
import AuthLayout from '@/components/AuthLayout.vue'
import FrontendLayout from '@/components/FrontendLayout.vue'
import { getCurrentUser } from '@/api/admin'

//アクセス バックエンド
const backendRoutes = [
  {
    path: '/back',
    redirect: '/back/dashboard',
    component: BackendLayout,
    children: [
      {
        path: 'dashboard',
        component: () => import('@/views/dashboard.vue'),
        meta: {
          title: '数据分析',
          icon: 'PieChart'
        }
      },
      {
        path: 'knowledge',
        component: () => import('@/views/knowledge.vue'),
        meta: {
          title: '知识文章',
          icon: 'ChatLineSquare'
        }
      },
      {
        path: 'consultations',
        component: () => import('@/views/consultations.vue'),
        meta: {
          title: '咨询记录',
          icon: 'Message'
        }
      },
      {
        path: 'emotional',
        component: () => import('@/views/emotional.vue'),
        meta: {
          title: '情感分析',
          icon: 'User'
        }
      }
    ]
  },
  {
    path: '/auth',
    component: AuthLayout,
    children: [
      {
        path: 'login',
        component: () => import('@/views/login.vue'),
        meta: {
          title: '登录',
        }
      },
      {
        path: 'register',
        component: () => import('@/views/register.vue'),
        meta: {
          title: '注册',
        }
      }
    ]
  }
]
const frontendRoutes = [
  {
    path: '/',
    component: FrontendLayout,
    children: [
      {
        path: '',
        component: () => import('@/views/home.vue')
      },
      {
        path: 'consultation',
        component: () => import('@/views/consultation.vue')
      },
      {
        path: 'emotion-diary',
        component: () => import('@/views/emotionDiary.vue')
      },
      {
        path: 'knowledge',
        component: () => import('@/views/frontendKnowledge.vue')
      },
      {
        path: 'knowledge/article/:id',
        component: () => import('@/views/articleDetail.vue'),
        props: true
      }
    ]
  }
]
const router = createRouter({
  history: createWebHistory(),
  routes: [...backendRoutes, ...frontendRoutes]
})


// 路由前置守卫
router.beforeEach(async (to, from, next) => {
  const token = localStorage.getItem('token')

  // 无 token：后台路由强制去登录，其余放行
  if (!token) {
    if (to.path.startsWith('/back')) {
      next('/auth/login')
    } else {
      next()
    }
    return
  }

  // 读取本地缓存的用户信息
  let userInfo = null
  try {
    const userInfoStr = localStorage.getItem('userInfo')
    userInfo = userInfoStr ? JSON.parse(userInfoStr) : null
  } catch (e) {
    // 缓存脏了，清掉后会走下面的补拉逻辑
    localStorage.removeItem('userInfo')
    userInfo = null
  }

  // 有 token 但 userInfo 丢失（清缓存、换标签页等）：调用 /user/current 校验 token 并补齐
  if (!userInfo) {
    try {
      const data = await getCurrentUser()
      if (!data || !data.userInfo) {
        throw new Error('无法获取当前用户信息')
      }
      userInfo = data.userInfo
      localStorage.setItem('userInfo', JSON.stringify(userInfo))
      if (data.token) {
        localStorage.setItem('token', data.token)
      }
    } catch (e) {
      // token 失效或后端异常：清理登录态回登录页
      localStorage.removeItem('token')
      localStorage.removeItem('userInfo')
      next('/auth/login')
      return
    }
  }

  if (userInfo.userType == 2) {
    // 管理员：只允许访问后台
    if (to.path.startsWith('/back')) {
      next()
    } else {
      next('/back/dashboard')
    }
  } else if (userInfo.userType == 1) {
    // 普通用户：不能访问后台与登录/注册页
    if (to.path.startsWith('/back') || to.path.startsWith('/auth')) {
      next('/')
    } else {
      next()
    }
  } else {
    next()
  }
})


export default router