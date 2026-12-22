FROM ubuntu:24.04

ENV DEBIAN_FRONTEND=noninteractive
RUN apt-get update && apt-get install -y --no-install-recommends \
      ca-certificates openjdk-21-jre xvfb x11vnc novnc websockify openbox \
      x11-utils x11-xserver-utils xfonts-base fonts-dejavu-core tini \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --uid 10001 --create-home --shell /bin/bash freecol \
    && mkdir -p /tmp/.X11-unix && chmod 1777 /tmp/.X11-unix

COPY start-session.sh /usr/local/bin/freecol-browser-session
COPY wait-for-app.py /usr/local/lib/freecol-wait-for-app.py
COPY index.html /usr/share/novnc/index.html
RUN sed -i 's/\r$//' /usr/local/bin/freecol-browser-session \
    && chmod 755 /usr/local/bin/freecol-browser-session

ENV DISPLAY=:99 HOME=/home/freecol USER=freecol LOGNAME=freecol
WORKDIR /workspace
USER 10001:10001
EXPOSE 6080
HEALTHCHECK --interval=10s --timeout=3s --start-period=120s --retries=3 \
  CMD python3 -c "import json,urllib.request; assert json.load(urllib.request.urlopen('http://127.0.0.1:6080/session.json', timeout=2))['state']=='ready'"
ENTRYPOINT ["/usr/bin/tini", "--", "/usr/local/bin/freecol-browser-session"]
