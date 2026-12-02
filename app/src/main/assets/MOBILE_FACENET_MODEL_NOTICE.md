# MobileFaceNet model notice

- Model: Qualcomm MobileFaceNet, LiteRT float export, release `v0.67.0`
- Source: `https://huggingface.co/qualcomm/MobileFaceNet`
- Download: `https://qaihub-public-assets.s3.us-west-2.amazonaws.com/qai-hub-models/models/mobile_facenet/releases/v0.67.0/mobile_facenet-tflite-float.zip`
- Repository license: Apache License 2.0
- Runtime metadata: LiteRT 1.4.2; two RGB float32 NCHW inputs `[1,3,112,112]`; output `[2,128]`
- Bundled file SHA-256: `153E303D70DCEFA0B5052C0A1719DDE417EB6F48020CD13F5BDC6E39C48C59F7`

This model is used only for the course-project face-verification demonstration. Its threshold must be calibrated on a representative validation set before any production use. It is not a certified banking biometric product.
