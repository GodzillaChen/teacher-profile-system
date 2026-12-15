// Flat Config / ESLint 9
import js from "@eslint/js";
import pluginVue from "eslint-plugin-vue";
import vueParser from "vue-eslint-parser";

export default [
    js.configs.recommended,
    ...pluginVue.configs["flat/recommended"],
    {
        files: ["**/*.vue"],
        languageOptions: {
            parser: vueParser,
            parserOptions: {
                ecmaVersion: "latest",
                sourceType: "module",
            },
        },
    },
    {
        ignores: ["dist/**", "node_modules/**", "backend/**", "backup/**", "backups/**", "*.tar.gz"],
        languageOptions: {
            globals: {
                ...js.configs.recommended.languageOptions?.globals,
                // vitest globals
                describe: "readonly",
                it: "readonly",
                test: "readonly",
                expect: "readonly",
                beforeEach: "readonly",
                afterEach: "readonly",
                beforeAll: "readonly",
                afterAll: "readonly",
                vi: "readonly",
            },
        },
        rules: {
            "no-undef": "off",
            "no-unused-vars": ["warn", { argsIgnorePattern: "^_" }],
            "vue/multi-word-component-names": "off",
            "vue/html-self-closing": "off",
            // 子组件 v-model 绑定父组件 reactive 对象属性是 Vue 社区常见模式
            "vue/no-mutating-props": "off",
            // catch {} 空块在很多场景下是合理的（如吞掉异常）
            "no-empty": "off",
            // $emit 事件名不强制声明
            "vue/require-explicit-emits": "off",
        },
    },
];
