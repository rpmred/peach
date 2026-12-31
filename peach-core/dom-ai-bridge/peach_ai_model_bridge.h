#ifndef PEACH_CORE_DOM_AI_BRIDGE_PEACH_AI_MODEL_BRIDGE_H_
#define PEACH_CORE_DOM_AI_BRIDGE_PEACH_AI_MODEL_BRIDGE_H_

#include <string>

#include "base/functional/callback.h"
#include "url/origin.h"

namespace peach::dom_ai {

// Rewires chrome/browser/ai/ (AIManager / AIOnDeviceSession) so renderer
// calls to window.LanguageModel route to Peach's local Model Mesh instead of
// Google's closed Gemini Nano weights. Never exposes user skills or cookies.
class PeachAiModelBridge {
 public:
  virtual ~PeachAiModelBridge() = default;

  using AvailabilityCallback = base::OnceCallback<void(std::string status)>;
  using PromptCallback = base::OnceCallback<void(std::string response)>;

  virtual void CheckAvailability(const url::Origin& caller_origin,
                                 AvailabilityCallback callback) = 0;

  virtual void ExecutePrompt(const url::Origin& caller_origin,
                             const std::string& session_id,
                             const std::string& prompt_text,
                             PromptCallback callback) = 0;
};

}  // namespace peach::dom_ai

#endif  // PEACH_CORE_DOM_AI_BRIDGE_PEACH_AI_MODEL_BRIDGE_H_
