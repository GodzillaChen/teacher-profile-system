// Tailwind CSS 配置文件
// @author skye17
/** @type {import('tailwindcss').Config} */
export default {
  // content：指定扫描范围，Tailwind 只生成这些文件里实际用到的 class（按需生成，体积小）
  content: ['./index.html', './src/**/*.{vue,js}'],
  // 主题扩展：系统配色（深蓝主色 primary、橙黄强调色 accent、三级预警色等）与默认中文字体
  theme: {
    extend: {
      colors: {
        primary: '#003366',
        'primary-light': '#1a4d80',
        accent: '#FFB800',
        'accent-light': '#FFD04D',
        warning: '#FF7A45',
        danger: '#F53F3F',
        success: '#00B42A',
        'bg-page': '#F5F7FA',
        'border-light': '#E5E6EB'
      },
      fontFamily: {
        sans: ['Microsoft YaHei', 'PingFang SC', 'sans-serif']
      }
    }
  },
  plugins: []
}
