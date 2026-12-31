#ifndef PEACH_DESKTOP_CHROMIUM_WIN_SRC_WIN_PRESENCE_BRIDGE_H_
#define PEACH_DESKTOP_CHROMIUM_WIN_SRC_WIN_PRESENCE_BRIDGE_H_

#include <functional>
#include <string>

namespace peach::win {

// Host-side presence confirmation contract for HostGuard's `needs_presence`
// decision on Windows (backed by Windows Hello UserConsentVerifier).
class WinPresenceBridge {
 public:
  virtual ~WinPresenceBridge() = default;
  virtual void ConfirmPresence(const std::wstring& reason,
                               std::function<void(bool confirmed)> callback) = 0;
};

}  // namespace peach::win

#endif  // PEACH_DESKTOP_CHROMIUM_WIN_SRC_WIN_PRESENCE_BRIDGE_H_
