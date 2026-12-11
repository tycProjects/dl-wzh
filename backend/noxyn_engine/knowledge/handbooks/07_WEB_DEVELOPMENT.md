# Web Development Handbook

## Browser application structure

Keep presentation, domain state, and transport concerns separate. Use semantic HTML and native controls where possible. Make loading, empty, success, and failure states explicit. Validate input in the browser for usability and again on the server for correctness and security.

## State and asynchronous work

Define one source of truth. Keep derived values derived rather than copying them into extra state. Cancel or ignore stale requests when a user changes context. Handle duplicate submissions and optimistic updates with rollback behavior. Do not assume requests complete in the order they start.

## Performance

Measure on representative devices and networks. Optimize critical resources, image size and format, font loading, caching, JavaScript execution, rendering, and long tasks. Avoid shipping large dependencies for small features. Use code splitting only when it improves the real critical path.

## Accessibility

Use headings, landmarks, labels, keyboard interaction, visible focus, sufficient contrast, accessible names, meaningful alternative text, and reduced-motion support. Test without a mouse and at zoomed sizes. Do not convey status by color alone.

## Backend integration

Use TLS, validate schemas, enforce authorization, paginate collections, and handle rate limits and timeouts. Never embed private API credentials in browser code. CORS is not authentication. Protect state-changing endpoints against CSRF when cookie-based authentication is used.

## Release checklist

Check responsive layouts, keyboard navigation, console errors, failed requests, error states, security headers, source maps policy, environment configuration, and rollback behavior.
