import type { App } from 'vue'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'

/**
 * Element Plus 全局注册插件。
 *
 * 作用：
 * 1. 全局注册 Element Plus 所有组件。
 * 2. 解决 ElInput、ElButton、ElTable、ElDialog 等组件无法解析的问题。
 * 3. 设置 Element Plus 中文语言包。
 *
 * 当前阶段说明：
 * 你现在正在开发后台管理端业务页面。
 * 为了先稳定联调后端接口，推荐直接全局注册 Element Plus。
 * 后期如果要做按需引入，可以再通过 unplugin-vue-components 优化。
 */
export const setupElementPlus = (app: App<Element>) => {
  app.use(ElementPlus, {
    locale: zhCn
  })
}
