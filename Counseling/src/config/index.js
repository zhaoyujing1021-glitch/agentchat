// 后端本地上传资源统一走同源相对路径：/files/... 由 Vite 代理转发到 1236
// 这里留空即可，业务代码直接拼接后端返回的 /files/xxx 路径
export const fileBaseUrl = ''
