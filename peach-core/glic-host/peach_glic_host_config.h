#ifndef PEACH_CORE_GLIC_HOST_PEACH_GLIC_HOST_CONFIG_H_
#define PEACH_CORE_GLIC_HOST_PEACH_GLIC_HOST_CONFIG_H_

#include <string>

#include "url/gurl.h"

namespace peach::glic {

// Resolves the local/bundled peach-panel URL for Chromium's Glic WebContents
// host (desktop side panel, Android BottomSheet, and iOS Sheet) without
// requiring a Google account or Google AI subscription tier.
struct PeachGlicHostConfig {
  GURL guest_url;
  bool require_google_account = false;
  bool enable_skills_service = true;
};

class PeachGlicHostDelegate {
 public:
  virtual ~PeachGlicHostDelegate() = default;
  virtual PeachGlicHostConfig GetConfig() const = 0;
  virtual bool IsProfileEligibleWithoutGoogleAuth() const = 0;
};

}  // namespace peach::glic

#endif  // PEACH_CORE_GLIC_HOST_PEACH_GLIC_HOST_CONFIG_H_
