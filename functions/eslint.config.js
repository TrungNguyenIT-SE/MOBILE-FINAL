import js from "@eslint/js";

export default [
  js.configs.recommended,
  {
    files: ["**/*.js"],
    languageOptions: {
      ecmaVersion: 2022,
      sourceType: "module",
      globals: {
        atob: "readonly",
        btoa: "readonly",
        console: "readonly",
        crypto: "readonly",
        fetch: "readonly",
        Headers: "readonly",
        process: "readonly",
        Request: "readonly",
        Response: "readonly",
        TextEncoder: "readonly",
        URL: "readonly",
        URLSearchParams: "readonly"
      }
    },
    rules: {
      "max-len": ["error", {"code": 110, "ignoreComments": true}]
    }
  },
  {ignores: ["node_modules/**", ".wrangler/**"]}
];
