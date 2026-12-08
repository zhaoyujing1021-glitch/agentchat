import axios from 'axios'
import { ElMessage } from 'element-plus'

// 创建 axios 实例
const service = axios.create({
    baseURL: '/api', // 请求前缀（由 Vite 代理转发到 http://localhost:1236）
    timeout: 50000, // 请求超时时间
})

// 登录页路由（与 router/index.js 保持一致）
const LOGIN_PATH = '/auth/login'

// 清理登录态并跳转登录页
const redirectToLogin = () => {
    localStorage.removeItem('token')
    localStorage.removeItem('userInfo')
    // 已经在登录页时不再重复跳转，避免死循环
    if (!window.location.pathname.startsWith(LOGIN_PATH)) {
        window.location.href = LOGIN_PATH
    }
}

// 请求拦截器
service.interceptors.request.use(
    (config) => {
        const token = localStorage.getItem('token')
        if (token) {
            config.headers['token'] = token
        }
        return config
    },
    (error) => Promise.reject(error)
)

// 响应拦截器
service.interceptors.response.use(
    (response) => {
        const res = response.data

        // 非统一包装结构（如二进制流、纯文本）原样返回
        if (!res || typeof res !== 'object' || !('code' in res)) {
            return res
        }

        const code = String(res.code)

        // 业务成功：直接返回 data.data，调用方拿到的就是业务数据
        if (code === '200') {
            return res.data
        }

        // 业务层未登录 / token 失效：清登录态并跳转
        if (code === '401' || code === 'A0301') {
            ElMessage.error(res.msg || '登录已过期，请重新登录')
            redirectToLogin()
            return Promise.reject(res)
        }

        // 其余非 200：统一提示并 reject，不再把整个 AxiosResponse 透传出去
        ElMessage.error(res.msg || '请求失败')
        return Promise.reject(res)
    },
    (error) => {
        const { response } = error

        // HTTP 401：token 缺失 / 失效（由后端 JwtAuthticationFilter 直接返回）
        if (response && response.status === 401) {
            ElMessage.error(response.data?.msg || '登录已过期，请重新登录')
            redirectToLogin()
            return Promise.reject(response.data || error)
        }

        const msg =
            response?.data?.msg ||
            (error.code === 'ECONNABORTED'
                ? '请求超时，请稍后重试'
                : '网络异常，请确认后端服务已启动')

        ElMessage.error(msg)
        return Promise.reject(response?.data || error)
    }
)

export default service
