<script setup lang="tsx">
import { reactive, ref, watch, onMounted, unref } from 'vue'
import { Form, FormSchema } from '@/components/Form'
import { useI18n } from '@/hooks/web/useI18n'
import { ElCheckbox, ElMessage } from 'element-plus'
import { useForm } from '@/hooks/web/useForm'
import { useRouter } from 'vue-router'
import type { RouteLocationNormalizedLoaded, RouteRecordRaw } from 'vue-router'
import { useValidator } from '@/hooks/web/useValidator'
import { useUserStore } from '@/store/modules/user'
import { usePermissionStore } from '@/store/modules/permission'
import { BaseButton } from '@/components/Button'
import type { AdminLoginDTO } from '@/api/login/types'

const { required } = useValidator()

const userStore = useUserStore()

const permissionStore = usePermissionStore()

const router = useRouter()

const { t } = useI18n()

const rules = {
  username: [required()],
  password: [required()]
}

const remember = ref(userStore.getRememberMe)

const loading = ref(false)

const redirect = ref<string>('')

const schema = reactive<FormSchema[]>([
  {
    field: 'title',
    colProps: {
      span: 24
    },
    formItemProps: {
      slots: {
        default: () => {
          return <h2 class="text-2xl font-bold text-center w-[100%]">校园跑跑管理后台</h2>
        }
      }
    }
  },
  {
    field: 'username',
    label: t('login.username'),
    component: 'Input',
    value: 'admin',
    colProps: {
      span: 24
    },
    componentProps: {
      placeholder: '请输入管理员账号'
    }
  },
  {
    field: 'password',
    label: t('login.password'),
    component: 'InputPassword',
    value: '',
    colProps: {
      span: 24
    },
    componentProps: {
      style: {
        width: '100%'
      },
      placeholder: '请输入管理员密码'
    }
  },
  {
    field: 'tool',
    colProps: {
      span: 24
    },
    formItemProps: {
      slots: {
        default: () => {
          return (
            <div class="flex justify-between items-center w-[100%]">
              <ElCheckbox v-model={remember.value} label={t('login.remember')} size="small" />
            </div>
          )
        }
      }
    }
  },
  {
    field: 'login',
    colProps: {
      span: 24
    },
    formItemProps: {
      slots: {
        default: () => {
          return (
            <div class="w-[100%]">
              <BaseButton loading={loading.value} type="primary" class="w-[100%]" onClick={signIn}>
                {t('login.login')}
              </BaseButton>
            </div>
          )
        }
      }
    }
  }
])

const { formRegister, formMethods } = useForm()

const { getFormData, getElFormExpose, setValues } = formMethods

const initLoginInfo = () => {
  const loginInfo = userStore.getLoginInfo

  if (loginInfo) {
    setValues({
      username: loginInfo.username,
      password: ''
    })
  }
}

onMounted(() => {
  initLoginInfo()
})

watch(
  () => router.currentRoute.value,
  (route: RouteLocationNormalizedLoaded) => {
    redirect.value = route?.query?.redirect as string
  },
  {
    immediate: true
  }
)

/**
 * 登录成功后保存 token、用户信息、角色和权限，再进入首页。
 */
const signIn = async () => {
  const formRef = await getElFormExpose()

  await formRef?.validate(async (isValid) => {
    if (!isValid) {
      return
    }

    loading.value = true

    try {
      const formData = await getFormData<AdminLoginDTO>()

      const loginData: AdminLoginDTO = {
        username: formData.username,
        password: formData.password
      }

      if (unref(remember)) {
        userStore.setLoginInfo({
          username: loginData.username,
          password: ''
        })
      } else {
        userStore.setLoginInfo(undefined)
      }

      userStore.setRememberMe(unref(remember))

      await userStore.login(loginData)
      await userStore.getCurrentUser()

      await permissionStore.generateRoutes('static').catch(() => {})

      permissionStore.getAddRouters.forEach((route) => {
        const routeName = route.name as string | undefined

        if (routeName && router.hasRoute(routeName)) {
          return
        }

        router.addRoute(route as RouteRecordRaw)
      })

      permissionStore.setIsAddRouters(true)

      ElMessage.success('登录成功')

      const targetPath = redirect.value || permissionStore.addRouters[0]?.path || '/'

      router.push({
        path: targetPath
      })
    } finally {
      loading.value = false
    }
  })
}
</script>

<template>
  <Form
    :schema="schema"
    :rules="rules"
    label-position="top"
    hide-required-asterisk
    size="large"
    class="dark:(border-1 border-[var(--el-border-color)] border-solid)"
    @register="formRegister"
  />
</template>
