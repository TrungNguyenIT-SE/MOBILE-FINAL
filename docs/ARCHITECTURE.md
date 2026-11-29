# Kiến trúc nền tảng

```text
Activity/Fragment + ViewBinding
              |
          ViewModel
              |
           Use Case
              |
        Repository API
              |
Firebase / backend / provider adapters
```

EPIC 0 chỉ tạo các primitive dùng chung: `UiState`, `AppError`, logger, network monitor, app container và Navigation. Feature package được thêm theo từng vertical slice; Fragment không được truy cập Firebase trực tiếp.

Logger verbose bị tắt trong release. Logger không được nhận secret hoặc dữ liệu tài chính. Network monitor là app-scoped dependency và phát trạng thái qua LiveData.
