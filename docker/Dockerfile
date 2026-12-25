# Recipe for native VV8 Chromium. Build on native x86_64 Linux.
# The operator must replace this immutable digest before building; 'latest' is rejected by scan preflight.
FROM visiblev8/vv8-base@sha256:<64-hex-character-digest-required>
USER root
RUN apt-get update && apt-get install -y --no-install-recommends xvfb xdpy openbox fonts-liberation fonts-noto-color-emoji python3 python3-pip && rm -rf /var/lib/apt/lists/*
RUN python3 -m pip install --no-cache-dir --break-system-packages 'websockets==15.0.1' 'PyYAML==6.0.3'
COPY docker/entrypoint.sh /opt/peach/entrypoint.sh
RUN chmod 0755 /opt/peach/entrypoint.sh
WORKDIR /work/output
ENTRYPOINT ["/opt/peach/entrypoint.sh"]
