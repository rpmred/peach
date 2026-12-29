# Build only against a real approved immutable VisibleV8 base reference.
# Example: docker build -f peach-scan/docker/Dockerfile --build-arg VV8_IMAGE=visiblev8/vv8-base@sha256:<digest> .
ARG VV8_IMAGE
FROM ${VV8_IMAGE}
USER root
# xdpyinfo, which the entrypoint waits on, is in x11-utils.
RUN apt-get update && apt-get install -y --no-install-recommends xvfb x11-utils openbox fonts-liberation fonts-noto-color-emoji python3 python3-pip && rm -rf /var/lib/apt/lists/*
RUN python3 -m pip install --no-cache-dir --break-system-packages 'websockets==15.0.1' 'PyYAML==6.0.3'
COPY peach-scan/docker/entrypoint.sh /opt/peach/entrypoint.sh
# Fail the build, not the first scan, if the base is not what peach expects.
RUN chmod 0755 /opt/peach/entrypoint.sh && test -x /opt/chromium.org/chromium/chrome \
    && python3 -c 'import sys, websockets, yaml; assert sys.version_info >= (3, 11), sys.version'
WORKDIR /work/output
ENTRYPOINT ["/opt/peach/entrypoint.sh"]
