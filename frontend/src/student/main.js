import Vue from 'vue'
import App from './App.vue'
import { setNotifier } from '../api'
import { bus } from '../bus'

Vue.config.productionTip = false
setNotifier((msg) => bus.$emit('toast', msg))
Vue.prototype.$ok = function (msg) {
  bus.$emit('toast', msg, 'success')
}

new Vue({ render: (h) => h(App) }).$mount('#app')
