# Networking and Protocols

## Mental model

A network request crosses multiple independent systems: name resolution, routing, transport, TLS, proxy/load balancer, application, and dependencies. A timeout rarely identifies which layer failed. Capture timestamps, correlation IDs, DNS answers, connection state, status codes, and service logs where authorized.

## Core concepts

- DNS maps names to records and is cached at multiple layers.
- TCP provides an ordered byte stream, not message boundaries.
- UDP provides datagrams without TCP-style delivery guarantees.
- TLS authenticates endpoints and protects confidentiality/integrity when configured correctly.
- HTTP defines request/response semantics; HTTP/2 and HTTP/3 change transport behavior but not application intent.
- WebSockets provide a long-lived bidirectional channel and require authentication, authorization, heartbeat, reconnect, and backpressure design.

## Reliability

Set connection and request timeouts separately. Use bounded retries only for retryable operations and make writes idempotent. Apply exponential backoff with jitter. Avoid retry amplification during outages. Respect cancellation and propagate deadlines through service calls.

## API boundaries

Validate content type, payload size, schema, authentication, and authorization. Limit pagination and query complexity. Do not leak internal stack traces. Use consistent error codes and correlation identifiers. Treat all client data as untrusted even when the client is first-party.

## Debug checklist

1. Is DNS resolution correct from the failing environment?
2. Can the client establish a connection and validate TLS?
3. Is a proxy or gateway rewriting or rejecting the request?
4. Did the server receive the request? Check correlated logs.
5. Did the server fail locally or while calling a dependency?
6. Is the issue intermittent, regional, load-related, or version-specific?
7. Can the issue be reproduced with a minimal request and safe test data?
