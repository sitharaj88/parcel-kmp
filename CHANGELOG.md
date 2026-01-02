# Changelog

All notable changes to this project will be documented in this file.

## [1.0.0] - 2024-01-02

### Added

- **Core API**
  - `Parcel.pick()` - Pick single file with type filtering
  - `Parcel.pickMultiple()` - Pick multiple files
  - `Parcel.pickDirectory()` - Select directories
  - `Parcel.save()` - Save data to file with save dialog
  - `Parcel.saveText()` - Save text content
  - `Parcel.capturePhoto()` - Camera photo capture
  - `Parcel.captureVideo()` - Camera video recording
  - `Parcel.share()` - Native sharing (files, text, URLs)
  - `Parcel.readBytes()` - Read file as bytes
  - `Parcel.readText()` - Read file as text
  - `Parcel.receiveFlow()` - Flow for receiving shared content

- **Configuration Types**
  - `PickConfig` - File type filters, max count, title
  - `SaveConfig` - Suggested name, MIME type, title
  - `CaptureConfig` - Front camera, video quality, max duration
  - `FileType` - All, Images, Videos, Audio, Documents, Custom

- **Result Handling**
  - `ParcelResult<T>` - Success, Cancelled, Error
  - `.onSuccess()`, `.onError()`, `.onCancelled()` extensions
  - `.map()` extension for transforming results

- **Platform Capabilities**
  - `ParcelCapabilities` - Runtime feature detection

- **Compose Integration**
  - `rememberParcelLauncher()` - Compose launcher with callbacks
  - `ParcelLauncher` - Methods for all operations

### Platform Support

| Feature | Android | iOS | Desktop | Web (JS) |
|---------|---------|-----|---------|----------|
| Pick Files | ✅ | ✅ | ✅ | ✅ |
| Pick Directory | ✅ | ✅ | ✅ | ✅ |
| Save Files | ✅ | ✅ | ✅ | ✅ |
| Camera | ✅ | ✅ | ❌ | ❌ |
| Share | ✅ | ✅ | ⚠️ | ⚠️ |
| Read Files | ✅ | ✅ | ✅ | ❌ |
