# Backend Coding Guidelines

1. **Coding Standards:** Follow coding, security, and industry best practices. Write clean, readable, reusable, extensible, and maintainable code. Follow SOLID principles and separation of concerns.

2. **Architecture:** Follow **Modular Monolith Architecture**. Organize the application by business domain/feature (e.g., `transaction`, `dashboard`, `user`). Within each feature, create packages such as `controller`, `service`, `dto`, `mapper`, `exception`, `model`, `enums`, and `validator` wherever required. Maintain clear module boundaries and avoid unnecessary coupling. Do not create empty or unnecessary packages.

3. **Documentation:** Add meaningful Javadoc comments to public classes and methods, especially where business logic or implementation details are not self-explanatory. Avoid redundant comments.

4. **Logging & Observability:** Implement structured logging with appropriate log levels. Include correlation IDs, metrics, and health checks wherever applicable. Never log sensitive information.

5. **Exception & Error Handling:** Keep controllers thin and delegate business logic to service classes. Use custom exceptions for business-specific errors and a centralized global exception handler for consistent error responses. Never expose internal implementation details or stack traces through APIs.

6. **REST API Design:** Follow REST API best practices, including appropriate HTTP methods and status codes, consistent request/response structures, input validation, pagination, sorting, filtering, and API versioning where required.

7. **Database & Transactions:** Follow database design best practices, use transactions with appropriate boundaries, optimize queries, prevent N+1 query problems, and manage schema changes through database migrations.

8. **Testing:** Write unit and integration tests for all significant functionality. Cover positive, negative, boundary, and failure scenarios. Ensure existing tests continue to pass.

9. **Performance & Scalability:** Write efficient code and database queries. Avoid unnecessary processing and database calls. Use caching and asynchronous processing wherever appropriate.

10. **Configuration & Dependencies:** Externalize environment-specific configurations, never hardcode secrets or credentials, and use dependency injection. Keep dependencies minimal and maintain compatible versions.

11. **AI Coding Agent Instructions:**
    - Inspect the existing codebase, architecture, and coding conventions before making changes.
    - Reuse existing implementations and patterns wherever possible.
    - Avoid unnecessary abstractions, dependencies, refactoring, or architectural changes.
    - Do not modify unrelated functionality.
    - Maintain backward compatibility wherever possible.
    - Update relevant tests and documentation whenever functionality changes.
    - Ensure the code compiles and all relevant tests pass before considering the task complete.