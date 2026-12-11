# Safe Refactoring

1. Record current behavior with tests or characterization examples.
2. Identify consumers, public interfaces, and hidden dependencies.
3. Define the intended structural change without changing behavior.
4. Make one small transformation at a time.
5. Run tests after each meaningful step.
6. Avoid unrelated feature changes and formatting churn.
7. Compare API and data contracts.
8. Profile if runtime behavior could change.
9. Review the final diff and rollback path.
10. Document any intentional compatibility change separately.
