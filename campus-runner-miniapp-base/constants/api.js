/**
 * 后端 API 地址配置。
 *
 * 开发阶段：
 * 1. 后端在本机 IDEA 启动时，可以使用 http://localhost:8080/app-api/v1。
 * 2. 如果微信开发者工具请求 localhost 失败，改成你电脑的局域网 IP。
 * 3. 如果后端运行在 Ubuntu 虚拟机里，改成虚拟机 IP。
 *
 * 上线阶段：
 * 必须改成 HTTPS 域名，例如：
 * https://api.xxx.com/app-api/v1
 */
const BASE_URL = 'http://localhost:8080/app-api/v1'

module.exports = {
  BASE_URL
}
