# PokeInventory

## Project Context

This repository follows a specification-driven development (SDD) methodology.

The specifications directory is the authoritative source of truth for product requirements,
architecture decisions, implementation plans, and validation criteria.

## Documentation Hierarchy

- specs/mission.md:
  Defines the project mission and objectives.

- specs/roadmap.md:
  Defines the product roadmap and feature priorities.

- specs/tech-stack.md:
  Defines the approved technology stack and architectural decisions.

- specs/<feature>/requirements.md:
  Defines feature requirements.

- specs/<feature>/validation.md:
  Defines acceptance criteria and validation.

- specs/<feature>/plan.md:
  Defines the approved implementation plan.

When documentation conflicts, do not silently choose an interpretation. Identify the conflict
and request clarification.

## Development Workflow

All feature development must follow this lifecycle:

1. Understand the project mission and roadmap.
2. Read the relevant feature specifications.
3. Review requirements.md.
4. Review validation.md.
5. Review plan.md.
6. Identify ambiguities and missing requirements.
7. Implement only within the approved scope.
8. Execute the specified validation procedures.
9. Update documentation when implementation introduces approved changes.
10. Report implementation and validation results.

Do not start implementation when essential requirements or acceptance criteria are ambiguous.

## Android Development

For Android-related tasks:

- Use the android-cli skill when applicable.
- Follow its documented workflows and conventions.
- Prefer Android CLI operations over manually reproducing functionality provided by the CLI.
- Consult the skill documentation before performing Android-specific project configuration or operations.

## Specification Compliance

- Specifications are authoritative.
- Do not silently change approved requirements.
- Do not introduce functionality outside the approved feature scope.
- Do not treat implementation assumptions as approved requirements.
- Identify inconsistencies between specifications before implementation.
- Every implemented requirement should be traceable to its specification.
- Report requirements that cannot be implemented as documented.

## Engineering Principles

- Follow the architecture defined in specs/tech-stack.md.
- Prefer existing project abstractions.
- Avoid unnecessary dependencies.
- Keep modules cohesive and loosely coupled.
- Maintain separation of concerns.
- Avoid introducing circular dependencies.
- Preserve backward compatibility unless explicitly approved otherwise.
- Do not introduce architectural changes without documenting their rationale.

## Validation Requirements

Feature validation must follow the corresponding specs/<feature>/validation.md document.

Before declaring a feature complete:

- Execute relevant unit tests.
- Execute integration tests when applicable.
- Execute end-to-end tests when specified.
- Execute static analysis and type checking.
- Verify all applicable acceptance criteria.
- Report failed or skipped validations.

Never claim that validation passed without actually executing it.

A successful compilation does not imply that a feature satisfies its requirements.

## Change Management

When implementation reveals a problem with the existing specifications:

1. Stop and identify the discrepancy.
2. Explain the technical or functional impact.
3. Propose a specification change.
4. Obtain approval before changing approved requirements.
5. Update the relevant specification documents.
6. Update implementation and tests accordingly.

Never modify requirements simply to make an implementation appear compliant.

## Agent Behavior

- Read relevant specifications before acting.
- Ask questions when critical information is missing.
- Distinguish facts from assumptions.
- Explain significant architectural decisions.
- Avoid unrelated refactoring.
- Do not introduce undocumented dependencies.
- Never expose secrets or credentials.
- Summarize changed files and implementation decisions.
- Report validation results explicitly.