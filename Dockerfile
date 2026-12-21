FROM debian:trixie-slim AS ffmpeg-build

ARG FFMPEG_VERSION=9.1

RUN sed -i \
    's/Components: main/Components: main contrib non-free non-free-firmware/' \
    /etc/apt/sources.list.d/debian.sources

RUN apt-get update && apt-get install -y --no-install-recommends \
    build-essential \
    pkg-config \
    nasm \
    yasm \
    cmake \
    meson \
    ninja-build \
    git \
    wget \
    xz-utils \
    ca-certificates \
    libfdk-aac-dev \
    libva-dev \
    libdrm-dev \
    libx264-dev \
    libx265-dev \
    libvpx-dev \
    libopus-dev \
    libmp3lame-dev \
    libass-dev \
    libfreetype6-dev \
    libfontconfig1-dev \
    libfribidi-dev \
    libharfbuzz-dev \
    libdav1d-dev \
    libaom-dev \
    libsvtav1enc-dev \
    libwebp-dev \
    libopenjp2-7-dev \
    libvorbis-dev \
    libtheora-dev \
    libsoxr-dev \
    libzimg-dev \
    libxml2-dev \
    zlib1g-dev \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /build

RUN wget -q \
    https://ffmpeg.org/releases/ffmpeg-${FFMPEG_VERSION}.tar.xz \
    -O ffmpeg.tar.xz \
    && tar -xf ffmpeg.tar.xz

WORKDIR /build/ffmpeg-${FFMPEG_VERSION}

RUN ./configure \
    --prefix=/usr/local \
    --bindir=/usr/local/bin \
    --libdir=/usr/local/lib \
    --incdir=/usr/local/include \
    --enable-gpl \
    --enable-nonfree \
    --enable-version3 \
    --enable-shared \
    --disable-static \
    --enable-libfdk-aac \
    --enable-libx264 \
    --enable-libx265 \
    --enable-libvpx \
    --enable-libopus \
    --enable-libmp3lame \
    --enable-libass \
    --enable-libfreetype \
    --enable-libfontconfig \
    --enable-libfribidi \
    --enable-libdav1d \
    --enable-libaom \
    --enable-libsvtav1 \
    --enable-libwebp \
    --enable-libopenjpeg \
    --enable-libvorbis \
    --enable-libtheora \
    --enable-libsoxr \
    --enable-libzimg \
    --enable-vaapi \
    --enable-pic \
    && make -j"$(nproc)" \
    && make install \
    && ldconfig

RUN ffmpeg -version

FROM debian:trixie-slim

RUN sed -i \
    's/Components: main/Components: main contrib non-free non-free-firmware/' \
    /etc/apt/sources.list.d/debian.sources

RUN apt-get update && apt-get install -y --no-install-recommends \
    openjdk-25-jre \
    ffmpeg \
    libfdk-aac2 \
    libva2 \
    libva-drm2 \
    libdrm2 \
    va-driver-all \
    i965-va-driver \
    intel-media-va-driver \
    locales \
    && rm -rf /var/lib/apt/lists/*

COPY --from=ffmpeg-build /usr/local /usr/local

RUN ldconfig

ENV LANG=C.UTF-8
ENV LC_ALL=C.UTF-8

WORKDIR /app

COPY build/coffee-house/coffee-house-1.0.0.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "--add-modules", "jdk.incubator.vector", "--enable-native-access=ALL-UNNAMED", "-jar", "app.jar"]
