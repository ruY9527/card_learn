/**
 * 环境配置文件
 * 
 * 使用方法：
 * 1. 本地开发：设置 ENV = 'development'
 * 2. 生产环境：设置 ENV = 'production'
 * 
 * 或者直接修改对应环境的 BASE_URL
 */

// 当前环境：development | production
// 发布生产小程序前把 ENV 改为 'production'，并把下方 production.BASE_URL 替换成真实已备案 HTTPS 域名。
const ENV = 'development'

// 环境配置
const envConfig = {
  // 本地开发（手机预览时把 localhost 换成开发机局域网 IP）
  development: {
    BASE_URL: 'http://localhost:8080',
    API_PREFIX: ''
  },

  // 生产环境：必须 HTTPS + 443 端口，小程序 request 合法域名也需在微信公众平台同步配置。
  // TODO: 把 https://api.example.com 替换为真实生产域名后再发布。
  production: {
    BASE_URL: 'https://api.example.com',
    API_PREFIX: ''
  }
}

// 获取当前环境配置
const currentConfig = envConfig[ENV]

// 导出配置
module.exports = {
  ENV,
  BASE_URL: currentConfig.BASE_URL,
  API_PREFIX: currentConfig.API_PREFIX,
  
  // 完整API地址
  getApiUrl: (path) => {
    return currentConfig.BASE_URL + path
  }
}