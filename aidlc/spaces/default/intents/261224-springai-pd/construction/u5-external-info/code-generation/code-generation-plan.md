# Code Generation Plan: U5 External Information

> Unit: `u5-external-info` (Bolt B5). Built from `functional-design/` (functional-spec, rules, entities), `nfr-design/`, `infrastructure-design/`, and `contract-design/contract-summary.md` (C8). Methodology: test-after, per `team.md`.

## Summary
- Builds: weather, hotel, and attraction adapters (OpenWeatherMap, Booking.com, Google Places) called independently through the OnlineInfo interface (C8).
- Touches: `src/main/java/com/travelassistant/externalinfo/**` (adapters, OnlineInfo interface, Section types), `src/test/java/com/travelassistant/externalinfo/**` (adapter tests).
- Tests: adapter tests for each source (happy path + failure cases), testing independent failure handling.

## Testing Contract

```json
{
  "version": 1,
  "methodology": "test-after",
  "source": "team",
  "ordering": "Implement each testable layer, then write and run that layer's tests.",
  "scope": "classic",
  "test_strategy": "standard",
  "project_type": "greenfield",
  "applicable_notes": [
    {
      "layer": "org",
      "text": "We treat tests as a first-class deliverable in every Bolt. The specific\nmethodology (TDD, BDD, ATDD, or classic test-after) is affirmed at\npractices-discovery and recorded in `team.md` under this heading with explicit\n`Methodology` and `Ordering` fields; Code Generation resolves those fields\nindependently from coverage, tooling, and scope notes.\n\nWhen no posture has been affirmed, our default per scope is:\n- **Methodology**: test-after\n- **Ordering**: implement each applicable testable layer, then write and run\n  that layer's tests.\n- `mvp`, `enterprise`, `feature`, `infra` add an 80% line-coverage\n  floor and CI execution before merge.\n- `bugfix`, `security-patch` add a targeted regression for the specific\n  bug/vulnerability and require the existing suite to remain green.\n- `express` uses the Minimal strategy: requirement-driven unit tests (one per\n  requirement, with a happy-path floor per component); existing tests remain\n  green.\n- `poc`, `refactor`, `workshop`, `classic` add no extra new-test floor and require the\n  existing suite to remain green.\n\nThe active `Test Strategy` still applies in every scope and determines test\nvolume/types. Scope floors are additive; they never reduce or replace the\nselected strategy.\n\nBuild and Test verifies defined coverage floors and affirmed quality targets;\nthey may not be weakened to make a step pass.\n\nAffirm a stricter posture in `team.md` if the team commits to one."
    },
    {
      "layer": "team",
      "text": "- **Methodology**: test-after\n- **Methodology evidence**: Affirmed by the human in the interview (Q3): test-after was accepted as the suggested default.\n- **Ordering**: Implement each testable layer, then write and run that layer's tests.\n- Coverage and tooling notes: the scope coverage floors from org.md (80% line coverage for mvp, enterprise, feature, and infra scopes, with CI execution before merge) still apply. Coverage floors may not be weakened to make a step pass."
    }
  ],
  "obligations": {
    "strategy": "standard",
    "strategy_volume": [
      "Five to eight tests per component.",
      "Unit tests plus integration tests for key boundaries.",
      "Add E2E, performance, or security tests when requirements demand them."
    ],
    "scope_floor": [
      "Keep the existing test suite green.",
      "This scope adds no extra new-test floor beyond the selected test strategy."
    ],
    "combination_rule": "Apply every selected-strategy obligation and every scope-floor obligation; neither replaces the other, and a targeted scope regression may add the narrowest necessary test type beyond the strategy default."
  },
  "plan_profile": {
    "methodology": "test-after",
    "runner_step": "Bootstrap the minimal test runner/configuration and record the exact unit-scoped command.",
    "runner_ready_before_first_test": true,
    "testable_layers": [
      "Data model / database behavior",
      "Repository / data access",
      "Business logic",
      "API / endpoint",
      "Frontend behavior"
    ],
    "steps": [
      "Project structure and production configuration skeleton.",
      "Bootstrap the minimal test runner/configuration and record the exact unit-scoped command.",
      "Data model / database behavior - implement.",
      "Data model / database behavior - write and run its tests after implementation.",
      "Repository / data access - implement.",
      "Repository / data access - write and run its tests after implementation.",
      "Business logic - implement.",
      "Business logic - write and run its tests after implementation.",
      "API / endpoint - implement.",
      "API / endpoint - write and run its tests after implementation.",
      "Frontend behavior - implement.",
      "Frontend behavior - write and run its tests after implementation.",
      "Environment/build configuration.",
      "Documentation and traceability."
    ]
  },
  "input_sha256": "sha256:73549ba0661a2bd952804987ccd03fa64760c8f151e04a4214a37a90c6ee172d",
  "contract_sha256": "sha256:4465874ef614cafc200a2b8a4b4c9bccf94711c6b0f9bf5e32d37ab6e3e5fe52"
}
```

## Steps
1. OnlineInfo interface and Section types (weather, hotel, attraction)
2. Weather adapter (OpenWeatherMap)
3. Hotel adapter (Booking.com)
4. Attraction adapter (Google Places)
5. Independent failure handling tests
6. Code summary and traceability
