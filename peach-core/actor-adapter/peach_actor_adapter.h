#ifndef PEACH_CORE_ACTOR_ADAPTER_PEACH_ACTOR_ADAPTER_H_
#define PEACH_CORE_ACTOR_ADAPTER_PEACH_ACTOR_ADAPTER_H_

#include <string>

#include "base/functional/callback.h"

namespace peach::actor {

// Translates Chromium's ai_page_content.mojom (AnnotatedPageContent) into
// peach-code v2 ObservationMessage JSON, and dispatches HostGuard-approved
// ProposalMessages through chrome/browser/actor/ (ActorKeyedService /
// ActorActionsRunner / AttemptFormFillingTool / ScriptTool).
class PeachActorAdapter {
 public:
  virtual ~PeachActorAdapter() = default;

  using ObservationCallback = base::OnceCallback<void(std::string observation_v2_json)>;
  using ReceiptCallback = base::OnceCallback<void(std::string receipt_v2_json)>;

  virtual void CaptureAnnotatedPageContent(int tab_id,
                                           ObservationCallback callback) = 0;

  // Caller MUST pass only proposals already approved by HostGuard on the host
  // boundary (never invoke actor::ActorActionsRunner directly from a planner).
  virtual void ExecuteApprovedProposal(int tab_id,
                                       const std::string& proposal_v2_json,
                                       const std::string& guard_decision_id,
                                       ReceiptCallback callback) = 0;
};

}  // namespace peach::actor

#endif  // PEACH_CORE_ACTOR_ADAPTER_PEACH_ACTOR_ADAPTER_H_
