class PeachError(Exception):
    """An expected, actionable Peach error."""


class ConfigurationError(PeachError):
    pass


class CDPError(PeachError):
    pass


class EngineUnavailable(PeachError):
    pass


class AnalysisError(PeachError):
    pass
