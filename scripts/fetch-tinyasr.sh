#!/usr/bin/env bash
# Downloads the tinyasr source and models at the pinned commit. The repository is about 2 GB, so it is never cloned.
set -euo pipefail
cd "$(dirname "$0")/.."

base=https://raw.githubusercontent.com/dkaraush/tinyasr/c2e03f26442ab2e4b9e14c3919a85eede2f86d84
source_dir=native/tinyasr
assets=app/src/main/assets

mkdir -p "$source_dir/src/lid" "$assets"
for file in Cargo.toml README.md LICENSE \
  src/{compat,context,fbank,ffi,file,kernels,lib,model,no_std_runtime,onnx,par,pool,session,text,tinypar,vad,zapformer}.rs \
  src/lid/{ffi,gemm,mod}.rs; do
  curl -fsSL "$base/$file" -o "$source_dir/$file"
done

for model in en-ru-uk.tzf silero_vad.onnx; do
  curl -fsSL "$base/models/$model.gz" | gunzip > "$assets/$model"
done
(cd "$assets" && shasum -a 256 -c <<'SUMS'
78ab8bfdf294829dcc804ec9403283bb9ce4e69483ea59812c49ea5934b7ee69  en-ru-uk.tzf
f6f4407b41e05e277e7f5cfd9b9ae957b1dfe763c6076a934734c0b448e09b31  silero_vad.onnx
SUMS
)
