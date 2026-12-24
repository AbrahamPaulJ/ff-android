// The content check's clearance, on the real ffpipe.cpp with a stand-in for the runtime.
//
// The rule: a loaded pipeline changes no frame until a content check of an INPUT has passed.
// What init() runs through the checker to prove the model works is not an input.
//
// Covers the swapper, the enhancer and the lip syncer. The face editor and the animator make
// the same test but need the LivePortrait weights file, so they are not loaded here.
// Built and run by build_and_test.sh; no models and no phone.
#include <cmath>
#include <cstdio>
#include <cstring>
#include <map>
#include <string>
#include <vector>

#include "ffnn.h"
#include "ffpipe.h"

// ---------------------------------------------------------------- the stand-in runtime
namespace {
struct Model { std::string name; std::vector<std::string> in; std::vector<std::vector<int>> shape; };
std::map<std::string, Model> g_models = {
    {"yoloface", {"yoloface", {"input"}, {{1, 3, 640, 640}}}},
    {"fan2d", {"fan2d", {"input"}, {{1, 3, 256, 256}}}},
    {"arcface", {"arcface", {"input"}, {{1, 3, 112, 112}}}},
    {"hyperswap", {"hyperswap", {"target", "source"}, {{1, 3, 256, 256}, {1, 512}}}},
    {"gpen", {"gpen", {"input"}, {{1, 3, 256, 256}}}},
    {"edtalk", {"edtalk", {"source", "target", "weight"}, {{1, 1, 80, 16}, {1, 3, 256, 256}, {1}}}},
    {"nsfw", {"nsfw", {"input"}, {{1, 3, 384, 384}}}},
};
std::string g_variant;
bool g_gateFails = false;
float g_gateLogit = 0.f;   // the first logit for a picture that passes; the second is 1
int g_gateRuns = 0;
}  // namespace

namespace ffnn {
bool init(Backend, const InitSpec&) { return true; }
Backend active() { return Backend::Qnn; }
Handle open(const std::string& n, Placement) {
  auto it = g_models.find(n);
  return it == g_models.end() ? nullptr : &it->second;
}
void release(Handle) {}
std::vector<std::string> inputNames(Handle h) { return ((Model*)h)->in; }
std::vector<std::vector<int>> inputShapes(Handle h) { return ((Model*)h)->shape; }
std::vector<std::string> outputNames(Handle) { return {"output"}; }
std::vector<std::vector<int>> outputShapes(Handle) { return {{1}}; }
const char* lastError() { return "stand-in failure"; }
std::vector<std::string> variantChain(Backend) { return {"v79"}; }
bool variantPresent(const std::string&) { return true; }
void useVariant(const std::string& v) { g_variant = v; }
const std::string& variant() { return g_variant; }

bool execute(Handle h, const std::vector<std::string>&, const std::vector<const float*>& data,
             std::vector<std::vector<float>>& outs) {
  const std::string& n = ((Model*)h)->name;
  outs.clear();
  if (n == "yoloface") {               // one face, 200 px wide, in the middle of a 512 frame
    const int A = 8400;
    std::vector<float> d((size_t)20 * A, 0.f);
    const float v[20] = {256, 256, 200, 240, 0.9f, 216, 230, 1, 296, 230, 1,
                         256, 270, 1, 224, 310, 1, 288, 310, 1};
    for (int c = 0; c < 20; ++c) d[(size_t)c * A] = v[c];
    outs.push_back(d);
  } else if (n == "fan2d") {
    outs.emplace_back((size_t)68 * 64 * 64, 0.f);
  } else if (n == "arcface") {
    outs.emplace_back(512, 1.f);
  } else if (n == "nsfw") {            // refuses a picture whose middle is white
    ++g_gateRuns;
    if (g_gateFails) return false;
    const bool white = data[0][(size_t)192 * 384 + 192] > 0.9f;
    outs.push_back(white ? std::vector<float>{3.f, 0.f} : std::vector<float>{g_gateLogit, 1.f});
  } else {                             // the three stages that draw a face
    outs.emplace_back((size_t)3 * 256 * 256, 0.9f);
  }
  return true;
}
}  // namespace ffnn

// ------------------------------------------------------------------------- the checks
static int g_failed = 0;
static void check(bool ok, const std::string& what) {
  printf("  %s  %s\n", ok ? "ok  " : "FAIL", what.c_str());
  if (!ok) ++g_failed;
}

static ffcv::Image picture(int value) {
  ffcv::Image img(512, 512, 3);
  std::memset(img.data.data(), value, img.data.size());
  return img;
}

static const std::vector<float> kMel(80 * 16, 0.f);

// Runs each stage on its own copy of a frame. `runs`: it must work and change the frame;
// otherwise it must fail with the content check's message and leave the frame alone.
static void stages(ffpipe::Pipeline& p, bool runs, const std::string& when) {
  const ffcv::Image frame = picture(60);
  const std::vector<ffpipe::Face> faces = p.analyse(frame);
  check(faces.size() == 1, when + ": the stand-in detector finds its face");
  const char* names[] = {"swapAll", "enhance", "syncLip"};
  for (int s = 0; s < 3; ++s) {
    ffcv::Image f = frame;
    const bool ok = s == 0 ? p.swapAll(f, faces)
                  : s == 1 ? p.enhance(f, faces) : p.syncLip(f, faces, kMel.data());
    const bool changed = f.data != frame.data;
    if (runs) check(ok && changed, when + ": " + names[s] + " runs");
    else check(!ok && !changed && p.error().find("content check has not run") != std::string::npos,
               when + ": " + names[s] + " refuses");
  }
}

int main() {
  printf("content clearance (ffpipe.cpp, stand-in models)\n");
  ffpipe::Config cfg;
  cfg.faceEnhance = true;
  cfg.portraitSkip = "not in this test";

  auto load = [&](ffpipe::Pipeline& p) {
    g_gateRuns = 0;
    const bool ok = p.init("", "", "", "hyperswap", cfg);
    check(ok, "init" + (ok ? std::string() : ": " + p.error()));
    // Twice: once with every other model, once through the check itself.
    check(g_gateRuns == 2, "init ran the checker's self-test");
    check(p.setSource(picture(60)), "a source is set");
  };

  {
    ffpipe::Pipeline p;
    load(p);
    stages(p, false, "fresh start");

    const std::vector<ffpipe::Face> faces = p.analyse(picture(60));
    ffcv::Image f = picture(60);
    check(p.syncLip(f, faces, nullptr) && f.data == picture(60).data,
          "fresh start: no voice is still not a failure");

    ffpipe::ContentVerdict v = p.checkContent(picture(255));
    check(v.ok && v.blocked, "the white picture is refused");
    stages(p, false, "after a refused picture");

    g_gateFails = true;
    v = p.checkContent(picture(60));
    g_gateFails = false;
    check(!v.ok, "a checker that fails gives no verdict");
    stages(p, false, "after a failed check");

    for (float bad : {NAN, -INFINITY, INFINITY}) {
      g_gateLogit = bad;
      v = p.checkContent(picture(60));
      g_gateLogit = 0.f;
      check(v.ok && !std::isfinite(v.score), "the checker runs and its score is not finite");
      stages(p, false, "after a score of " + std::to_string(bad));
    }

    v = p.checkContent(picture(60));
    check(v.ok && !v.blocked, "the other picture passes");
    stages(p, true, "after a passed picture");

    load(p);
    stages(p, false, "loaded again");
  }
  {
    // The enhancer and the lip syncer with the swapper off, when they alone change a frame.
    ffpipe::Pipeline p;
    load(p);
    p.setSwapEnabled(false);
    const std::vector<ffpipe::Face> faces = p.analyse(picture(60));
    ffcv::Image f = picture(60);
    check(!p.enhance(f, faces) && !p.syncLip(f, faces, kMel.data()) && f.data == picture(60).data,
          "swapper off, fresh start: the enhancer and the lip syncer refuse");
    p.checkContent(picture(60));
    check(p.syncLip(f, faces, kMel.data()) && f.data != picture(60).data,
          "swapper off, after a passed picture: the lip syncer runs");
  }
  printf(g_failed ? "%d FAILED\n" : "all passed\n", g_failed);
  return g_failed ? 1 : 0;
}
