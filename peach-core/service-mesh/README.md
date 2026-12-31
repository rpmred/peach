# `peach-core/service-mesh`

The single local control and runtime plane shared by `peach-agent`, `peach-panel`, `actor-adapter`, and `dom-ai-bridge`.

- **Guard Service:** Host-boundary `HostGuard` enforcement (grants, biometrics, SSRF, spend/origin limits).
- **Model Mesh:** `ModelRouter` + fail-closed `RemoteEgressConsent` routing across local runtimes (LiteRT-LM, MLX/`llama.cpp`, DirectML/Vulkan) and user-permitted cloud APIs.
- **Skills & State:** `SKILL.md` static validation/import + durable `AgentCheckpoint` persistence.
- **Forbidden here:** UI rendering, direct DOM manipulation, or unconsented remote egress.
