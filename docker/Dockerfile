# Build only against a real approved immutable VisibleV8 base reference.
# Example: docker build --build-arg VV8_IMAGE=your/base@sha256:<FULL_DIGIT> .
ARG VV8_IMAGE
FROM ${VV8_IMAGE}
USER root
RUN test -n "${VV8_IMAGE}" && apt-get update && apt-get install -y --no-install-recommends xvfb xdpy openbox fonts-liberation fonts-noto-color-emoji python3 python3-pip && rm -rf /var/lib/apt/lists/*
# Test the selected native Chromium binary and Linux python wheels before running.
RUN python3 -m pip install --no-cache-dir --break-system-packages 'websockets==15.0.1' 'PyYAML==6.0.3'
COPY docker/entrypoint.sh /opt/peach/entrypoint.sh
RUN chmod 0755 /opt/peach/entrypoint.sh && test -x /opt/chromium.org/chromium/chrome
WORKDIR /work/output
ENTRYPOINT ["/opt/peach/entrypoint.sh"]
