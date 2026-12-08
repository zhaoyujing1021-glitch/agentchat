<template>
  <div class="container">
    <div class="title">
      <div class="title-text">
        <h2>创建您的账户</h2>
        <p>请填写注册信息</p>
      </div>
    </div>
    <div class="form-container">
      <el-form label-position="top" :model="formData" :rules="rules" ref="submitFormRef">
        <el-form-item label="用户名或邮箱" prop="username">
          <el-input v-model="formData.username" placeholder="请输入用户名" size="large" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="formData.email" placeholder="请输入邮箱" size="large" />
        </el-form-item>
        <el-form-item label="昵称" prop="nickname">
          <el-input v-model="formData.nickname" placeholder="请输入昵称(可选)" size="large" />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="formData.phone" placeholder="请输入手机号(可选)" size="large" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="formData.password" placeholder="请输入密码" size="large" type="password" show-password />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="formData.confirmPassword" placeholder="请再次输入密码" size="large" type="password"
            show-password />
        </el-form-item>
        <el-form-item>
          <el-button class="btn" type="primary" size="large" @click="submitForm(submitFormRef)">注册</el-button>
        </el-form-item>

      </el-form>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { register} from '@/api/frontend'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'


const router = useRouter()

const formData = reactive({
  "username": "",
  "email": "",
  "nickname": "",
  "phone": "",
  "password": "",
  "confirmPassword": "",
  "gender": 0, // 性别
  "userType": 1 // 1为普通用户
})


const rules = reactive({
  "username": [
    { required: true, message: "请输入用户名", trigger: "blur" }
  ],
  "email": [
    { required: true, message: "请输入邮箱", trigger: "blur" }
  ],
  "password": [
    { required: true, message: "请输入密码", trigger: "blur" }
  ],
  "confirmPassword": [
    { required: true, message: "请输入确认密码", trigger: "blur" }
  ]
})
// 表单提交

const submitFormRef = ref(null)
const submitForm = async (formEl) => {
  if (!formEl) return
  formEl.validate(async (valid) => {
    if (!valid) return
    // 统一响应拦截器已剥掉 Result 外壳：成功即拿到 UserDetailResponseDTO
    // 失败会由拦截器统一提示并 reject，这里只需处理成功回调
    register(formData)
      .then(() => {
        ElMessage.success('注册成功')
        // 注册成功后跳转到登录页
        router.push('/auth/login')
      })
      .catch((err) => {
        // 错误提示已由 request.js 统一处理，此处仅兜底，避免未捕获的 rejection
        console.warn('注册失败：', err)
      })
  })
}
</script>