# 校园跑跑小程序基础模板

## 使用方式

1. 解压本模板。
2. 用微信开发者工具打开该目录。
3. 如果没有小程序 AppID，可以先使用测试号或 touristappid。
4. 修改 `constants/api.js` 中的 BASE_URL。

## 联调地址

开发阶段默认：

```js
const BASE_URL = 'http://localhost:8080/app-api/v1'
```

如果微信开发者工具请求 localhost 失败，请改成你的电脑局域网 IP 或 Ubuntu 虚拟机 IP。

例如：

```js
const BASE_URL = 'http://192.168.43.14:8080/app-api/v1'
```

## 登录流程

小程序调用 `wx.login()`，然后请求后端：

```http
POST /app-api/v1/auth/wx-login
```

后端返回 token 后，小程序保存到本地，并在后续请求头中携带：

```http
Authorization: Bearer token
```
