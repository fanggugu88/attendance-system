import Vue from 'vue'
import ElementUI from 'element-ui'
import 'element-ui/lib/theme-chalk/index.css'
import App from './App.vue'
import { setNotifier } from '../api'

Vue.use(ElementUI, { size: 'small' })
Vue.config.productionTip = false

setNotifier((msg) => Vue.prototype.$message({ message: msg, type: 'error', duration: 2600 }))
Vue.prototype.$notifyOk = function (msg) {
  this.$message({ message: msg, type: 'success', duration: 1800 })
}

new Vue({ render: (h) => h(App) }).$mount('#app')
