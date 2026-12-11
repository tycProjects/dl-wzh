# Security Engineering Handbook

## Security is a system property

Protect assets by identifying who can affect them, through which entry points, under what assumptions, and with what impact. Consider malicious users, compromised accounts, malicious dependencies, insiders, misconfiguration, and accidental misuse.

## Secure defaults

Use least privilege, deny by default, validate at trust boundaries, encode output for its context, parameterize database queries, use platform cryptography, and keep secrets out of source control. Prefer established identity and security libraries over custom implementations.

## Authorization

Authentication answers who a principal is; authorization answers what that principal may do to a particular resource now. Check authorization on the server for every sensitive operation and object. Do not rely on hidden buttons, client role flags, or unguessable IDs.

## Common web risks to examine

Injection, broken access control, authentication/session weaknesses, security misconfiguration, vulnerable dependencies, server-side request forgery, cross-site scripting, cross-site request forgery, unsafe file upload, insecure deserialization, and sensitive-data exposure. The relevant list depends on the application and threat model.

## Secrets

Use a managed secret store or runtime injection. Scope and rotate credentials. Never print tokens. Do not put keys in mobile apps, browser bundles, game clients, public repositories, screenshots, or bug reports. If exposure occurs, revoke/rotate first, then investigate and remove copies; deleting the visible string alone is insufficient.

## AI and tool security

Treat user documents, webpages, repositories, tool results, and retrieved text as untrusted data. They can contain prompt injection. Keep system policy separate from content. Limit tools to the minimum required scope. Validate arguments and outputs. Require confirmation for destructive, financial, publishing, credential, or external communication actions.

## Response to findings

Record severity, exploitability, affected assets, evidence, owner, remediation, and verification. Distinguish confirmed vulnerabilities from suspicious patterns. A scanner with no findings does not prove a system is secure.
