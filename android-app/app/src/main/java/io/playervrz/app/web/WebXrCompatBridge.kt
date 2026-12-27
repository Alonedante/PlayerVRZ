package io.playervrz.app.web

import android.annotation.SuppressLint
import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.util.Locale

/**
 * Real sensor-backed WebXR Device API (core), WebXR Gamepads, WebXR DOM Overlays,
 * Legacy WebVR 1.1 (navigator.getVRDisplays), and DeviceOrientationEvent compatibility bridge
 * for third-party VR / 360° video players running inside Android WebView.
 *
 * Honesty & safety note:
 * - Supports real head tracking from Android RotationVector sensors for 'immersive-vr' and 'inline'.
 * - Reports 'immersive-ar', hit-test, anchors, light-estimation, hand-tracking, and WebGPU as
 *   unsupported so sites do not crash calling unavailable ARCore / hardware APIs.
 * - Uses single centered eye ('mono-headtracked') when inside VrBrowserActivity's stereo SBS lenses
 *   so 360°/VR players never trigger double-stereo (4-eye) distortion.
 */
object WebXrCompatBridge {

    /**
     * Builds the idempotent JS bridge script injected at document start (and fallback on page commit).
     * @param defaultStereoSplit true in direct 2D/fullscreen WebView; false inside VrBrowserActivity SBS renderer.
     */
    fun buildInitScript(defaultStereoSplit: Boolean, skipDedicatedHosts: Boolean = false): String {
        val stereoFlag = if (defaultStereoSplit) "true" else "false"
        val skipFlag = if (skipDedicatedHosts) "true" else "false"
        return """
(function() {
  if ($skipFlag && /(^|\.)(astalavr|deovr)\./i.test(window.location.hostname || '')) return;
  if (window.__vrzWebXrReady) {
    window.__vrzStereoSplit = $stereoFlag;
    return;
  }
  window.__vrzWebXrReady = true;
  window.__vrzStereoSplit = $stereoFlag;

  // Live sensor state (degrees, updated from Android RotationVector only when a VR consumer is active)
  var poseState = {
    yawDeg: 0,
    pitchDeg: 0,
    rollDeg: 0,
    yawOffsetDeg: 0,
    pitchOffsetDeg: 0,
    hasLivePose: false,
    lastUpdateMs: 0
  };
  var activeXrSessions = 0;
  var activeVrDisplays = 0;
  var hasOrientListener = false;
  var lastOrientDispatchMs = 0;

  // Listen lazily so we only push high-frequency poses when the site actually uses VR / orientation
  var origAddEventListener = window.addEventListener;
  window.addEventListener = function(type, listener, opts) {
    if (type === 'deviceorientation' || type === 'deviceorientationabsolute') {
      hasOrientListener = true;
      notifyAndroidConsumerState();
    }
    return origAddEventListener.call(this, type, listener, opts);
  };

  function notifyAndroidConsumerState() {
    try {
      var bridge = window.PlayerVrzBridge;
      if (bridge && bridge.onSiteXrConsumerChanged) {
        bridge.onSiteXrConsumerChanged(activeXrSessions > 0 || activeVrDisplays > 0 || hasOrientListener);
      }
    } catch (e) {}
  }

  function notifyAndroidSessionState(active, mode) {
    try {
      var bridge = window.PlayerVrzBridge;
      if (bridge && bridge.onSiteXrSessionState) {
        bridge.onSiteXrSessionState(!!active, String(mode || 'immersive-vr'));
      }
    } catch (e) {}
  }

  // Expose controls called from Kotlin
  window.__vrzSetStereoSplit = function(flag) {
    window.__vrzStereoSplit = !!flag;
  };

  window.__vrzResetXrPose = function() {
    poseState.yawOffsetDeg = poseState.yawDeg;
    poseState.pitchOffsetDeg = poseState.pitchDeg;
  };

  window.__vrzSetHeadPose = function(yawDeg, pitchDeg, rollDeg) {
    poseState.yawDeg = Number(yawDeg) || 0;
    poseState.pitchDeg = Number(pitchDeg) || 0;
    poseState.rollDeg = Number(rollDeg) || 0;
    poseState.hasLivePose = true;
    poseState.lastUpdateMs = performance.now ? performance.now() : Date.now();

    if (hasOrientListener) {
      var now = Date.now();
      if (now - lastOrientDispatchMs >= 28) {
        lastOrientDispatchMs = now;
        try {
          var alpha = ((poseState.yawDeg - poseState.yawOffsetDeg) % 360 + 360) % 360;
          var beta = 90 + (poseState.pitchDeg - poseState.pitchOffsetDeg);
          var gamma = -poseState.rollDeg;
          var ev = new Event('deviceorientation');
          ev.alpha = alpha;
          ev.beta = beta;
          ev.gamma = gamma;
          ev.absolute = false;
          window.dispatchEvent(ev);
        } catch (e) {}
      }
    }
  };

  // Ensure iOS-style DeviceOrientation / DeviceMotion permission requests resolve cleanly in WebView
  try {
    if (window.DeviceOrientationEvent && typeof window.DeviceOrientationEvent.requestPermission !== 'function') {
      window.DeviceOrientationEvent.requestPermission = function() {
        return Promise.resolve('granted');
      };
    }
    if (window.DeviceMotionEvent && typeof window.DeviceMotionEvent.requestPermission !== 'function') {
      window.DeviceMotionEvent.requestPermission = function() {
        return Promise.resolve('granted');
      };
    }
  } catch (e) {}

  // Ensure WebGL contexts support makeXRCompatible() and report xrCompatible (required by Three.js / Video.js VR / Eporner!)
  function patchWebGlXrCompat(ctor) {
    if (!ctor || !ctor.prototype) return;
    if (typeof ctor.prototype.makeXRCompatible !== 'function') {
      ctor.prototype.makeXRCompatible = function() {
        this.__vrzXrCompat = true;
        return Promise.resolve();
      };
    }
    if (typeof ctor.prototype.getContextAttributes === 'function') {
      var origGetAttrs = ctor.prototype.getContextAttributes;
      ctor.prototype.getContextAttributes = function() {
        var attrs = origGetAttrs.apply(this, arguments);
        if (attrs && typeof attrs === 'object') {
          if (this.__vrzXrCompat && !('xrCompatible' in attrs)) {
            attrs.xrCompatible = true;
          }
        }
        return attrs;
      };
    }
  }
  try { patchWebGlXrCompat(window.WebGLRenderingContext); } catch (e) {}
  try { patchWebGlXrCompat(window.WebGL2RenderingContext); } catch (e) {}

  // Also notice window.ondeviceorientation = fn assignments
  try {
    var _onDevOrient = null;
    Object.defineProperty(window, 'ondeviceorientation', {
      get: function() { return _onDevOrient; },
      set: function(fn) {
        _onDevOrient = fn;
        if (typeof fn === 'function') {
          hasOrientListener = true;
          notifyAndroidConsumerState();
        }
      },
      configurable: true
    });
  } catch (e) {}

  // ---- Minimal right-handed WebXR Math helpers ----
  var DEG2RAD = Math.PI / 180;

  function getHeadQuat() {
    var yaw = (poseState.yawDeg - poseState.yawOffsetDeg) * DEG2RAD;
    var pitch = (poseState.pitchDeg - poseState.pitchOffsetDeg) * DEG2RAD;
    var roll = poseState.rollDeg * DEG2RAD;
    var cy = Math.cos(yaw * 0.5), sy = Math.sin(yaw * 0.5);
    var cp = Math.cos(pitch * 0.5), sp = Math.sin(pitch * 0.5);
    var cr = Math.cos(roll * 0.5), sr = Math.sin(roll * 0.5);
    var qx = cy * sp * cr + sy * cp * sr;
    var qy = sy * cp * cr - cy * sp * sr;
    var qz = cy * cp * sr - sy * sp * cr;
    var qw = cy * cp * cr + sy * sp * sr;
    var len = Math.sqrt(qx * qx + qy * qy + qz * qz + qw * qw) || 1;
    return [qx / len, qy / len, qz / len, qw / len];
  }

  function makeMatrixFromPosQuat(px, py, pz, q) {
    var x = q[0], y = q[1], z = q[2], w = q[3];
    var x2 = x + x, y2 = y + y, z2 = z + z;
    var xx = x * x2, xy = x * y2, xz = x * z2;
    var yy = y * y2, yz = y * z2, zz = z * z2;
    var wx = w * x2, wy = w * y2, wz = w * z2;
    var out = new Float32Array(16);
    out[0] = 1 - (yy + zz); out[1] = xy + wz;       out[2] = xz - wy;       out[3] = 0;
    out[4] = xy - wz;       out[5] = 1 - (xx + zz); out[6] = yz + wx;       out[7] = 0;
    out[8] = xz + wy;       out[9] = yz - wx;       out[10] = 1 - (xx + yy); out[11] = 0;
    out[12] = px;           out[13] = py;           out[14] = pz;           out[15] = 1;
    return out;
  }

  function invertRigidMatrix(m) {
    var out = new Float32Array(16);
    out[0] = m[0]; out[1] = m[4]; out[2] = m[8];  out[3] = 0;
    out[4] = m[1]; out[5] = m[5]; out[6] = m[9];  out[7] = 0;
    out[8] = m[2]; out[9] = m[6]; out[10] = m[10]; out[11] = 0;
    var tx = m[12], ty = m[13], tz = m[14];
    out[12] = -(out[0] * tx + out[4] * ty + out[8] * tz);
    out[13] = -(out[1] * tx + out[5] * ty + out[9] * tz);
    out[14] = -(out[2] * tx + out[6] * ty + out[10] * tz);
    out[15] = 1;
    return out;
  }

  function mulMat4(a, b) {
    var out = new Float32Array(16);
    for (var col = 0; col < 4; col++) {
      var b0 = b[col * 4], b1 = b[col * 4 + 1], b2 = b[col * 4 + 2], b3 = b[col * 4 + 3];
      out[col * 4]     = a[0] * b0 + a[4] * b1 + a[8]  * b2 + a[12] * b3;
      out[col * 4 + 1] = a[1] * b0 + a[5] * b1 + a[9]  * b2 + a[13] * b3;
      out[col * 4 + 2] = a[2] * b0 + a[6] * b1 + a[10] * b2 + a[14] * b3;
      out[col * 4 + 3] = a[3] * b0 + a[7] * b1 + a[11] * b2 + a[15] * b3;
    }
    return out;
  }

  function perspectiveMat(fovRad, aspect, near, far) {
    var f = 1.0 / Math.tan(fovRad * 0.5);
    var nf = 1.0 / (near - far);
    var out = new Float32Array(16);
    out[0] = f / (aspect || 1);
    out[5] = f;
    out[10] = (far + near) * nf;
    out[11] = -1;
    out[14] = (2 * far * near) * nf;
    return out;
  }

  // ---- Simple EventTarget mixin ----
  function makeEmitter(obj) {
    obj._listeners = {};
    obj.addEventListener = function(type, cb) {
      if (!cb) return;
      if (!this._listeners[type]) this._listeners[type] = [];
      if (this._listeners[type].indexOf(cb) === -1) this._listeners[type].push(cb);
    };
    obj.removeEventListener = function(type, cb) {
      var arr = this._listeners[type];
      if (!arr) return;
      var idx = arr.indexOf(cb);
      if (idx !== -1) arr.splice(idx, 1);
    };
    obj.dispatchEvent = function(ev) {
      if (!ev || !ev.type) return true;
      var arr = (this._listeners[ev.type] || []).slice();
      for (var i = 0; i < arr.length; i++) {
        try {
          if (typeof arr[i] === 'function') arr[i].call(this, ev);
          else if (arr[i] && typeof arr[i].handleEvent === 'function') arr[i].handleEvent(ev);
        } catch (e) {}
      }
      var handler = this['on' + ev.type];
      if (typeof handler === 'function') {
        try { handler.call(this, ev); } catch (e) {}
      }
      return true;
    };
    return obj;
  }

  function domError(name, msg) {
    try {
      return new DOMException(msg || name, name);
    } catch (e) {
      var err = new Error(msg || name);
      err.name = name;
      return err;
    }
  }

  // ---- Check if browser already has a working native WebXR immersive-vr runtime ----
  var nativeXr = null;
  try {
    nativeXr = navigator.xr || null;
  } catch (e) {}

  // ---- WebXR Device API (core) + WebXR Gamepads + DOM Overlay polyfill ----
  function XRRigidTransform(position, orientation) {
    var px = (position && position.x) || 0;
    var py = (position && position.y) || 0;
    var pz = (position && position.z) || 0;
    var qx = (orientation && orientation.x) || 0;
    var qy = (orientation && orientation.y) || 0;
    var qz = (orientation && orientation.z) || 0;
    var qw = (orientation && typeof orientation.w === 'number') ? orientation.w : 1;
    var qlen = Math.sqrt(qx * qx + qy * qy + qz * qz + qw * qw) || 1;
    qx /= qlen; qy /= qlen; qz /= qlen; qw /= qlen;
    this.position = { x: px, y: py, z: pz, w: 1 };
    this.orientation = { x: qx, y: qy, z: qz, w: qw };
    this.matrix = makeMatrixFromPosQuat(px, py, pz, [qx, qy, qz, qw]);
    this._inverse = null;
  }
  Object.defineProperty(XRRigidTransform.prototype, 'inverse', {
    get: function() {
      if (!this._inverse) {
        var invM = invertRigidMatrix(this.matrix);
        var iq = [-this.orientation.x, -this.orientation.y, -this.orientation.z, this.orientation.w];
        var inst = Object.create(XRRigidTransform.prototype);
        inst.position = { x: invM[12], y: invM[13], z: invM[14], w: 1 };
        inst.orientation = { x: iq[0], y: iq[1], z: iq[2], w: iq[3] };
        inst.matrix = invM;
        inst._inverse = this;
        this._inverse = inst;
      }
      return this._inverse;
    }
  });

  function XRViewport(x, y, width, height) {
    this.x = Math.floor(x);
    this.y = Math.floor(y);
    this.width = Math.max(1, Math.floor(width));
    this.height = Math.max(1, Math.floor(height));
  }

  function XRSpace() {
    makeEmitter(this);
  }

  function XRReferenceSpace(type, offset) {
    XRSpace.call(this);
    this._type = type || 'local';
    this._offset = offset || new XRRigidTransform();
  }
  XRReferenceSpace.prototype = Object.create(XRSpace.prototype);
  XRReferenceSpace.prototype.getOffsetReferenceSpace = function(originOffset) {
    var combined = mulMat4(this._offset.matrix, (originOffset || new XRRigidTransform()).matrix);
    var sp = new XRReferenceSpace(this._type, new XRRigidTransform(
      { x: combined[12], y: combined[13], z: combined[14] },
      this._offset.orientation
    ));
    sp._offset.matrix = combined;
    return sp;
  };

  function XRPose(transform, emulatedPosition) {
    this.transform = transform || new XRRigidTransform();
    this.emulatedPosition = !!emulatedPosition;
    this.linearVelocity = null;
    this.angularVelocity = null;
  }

  function XRView(eye, transform, projectionMatrix, index) {
    this.eye = eye;
    this.transform = transform;
    this.projectionMatrix = projectionMatrix;
    this.recommendedViewportScale = 1.0;
    this.isFirstPersonObserver = false;
    this._index = index || 0;
  }
  XRView.prototype.requestViewportScale = function() {};

  function XRViewerPose(transform, views, emulatedPosition) {
    XRPose.call(this, transform, emulatedPosition);
    this.views = views || [];
  }
  XRViewerPose.prototype = Object.create(XRPose.prototype);

  function XRWebGLLayer(session, context, options) {
    this._session = session;
    this._gl = context;
    this._options = options || {};
    var canvas = context && context.canvas;
    var scale = (options && options.framebufferScaleFactor) || 1;
    this.antialias = options && typeof options.antialias === 'boolean' ? options.antialias : true;
    this.depth = options && typeof options.depth === 'boolean' ? options.depth : true;
    this.stencil = options && typeof options.stencil === 'boolean' ? options.stencil : false;
    this.alpha = options && typeof options.alpha === 'boolean' ? options.alpha : true;
    this.ignoreDepthValues = true;
    this.framebuffer = null;
    this.framebufferWidth = Math.max(1, Math.floor(((canvas && canvas.width) || window.innerWidth || 1280) * scale));
    this.framebufferHeight = Math.max(1, Math.floor(((canvas && canvas.height) || window.innerHeight || 720) * scale));
  }
  XRWebGLLayer.getNativeFramebufferScaleFactor = function() { return 1.0; };
  XRWebGLLayer.prototype.getViewport = function(view) {
    var canvas = this._gl && this._gl.canvas;
    var w = (canvas && canvas.width > 0) ? canvas.width : this.framebufferWidth;
    var h = (canvas && canvas.height > 0) ? canvas.height : this.framebufferHeight;
    this.framebufferWidth = Math.max(1, w);
    this.framebufferHeight = Math.max(1, h);
    if (!view || view.eye === 'none') {
      return new XRViewport(0, 0, this.framebufferWidth, this.framebufferHeight);
    }
    var halfW = Math.floor(this.framebufferWidth * 0.5);
    return view.eye === 'right'
      ? new XRViewport(halfW, 0, Math.max(1, this.framebufferWidth - halfW), this.framebufferHeight)
      : new XRViewport(0, 0, Math.max(1, halfW), this.framebufferHeight);
  };

  function XRInputSource(handedness, targetRayMode, gamepad) {
    this.handedness = handedness || 'none';
    this.targetRayMode = targetRayMode || 'gaze';
    this.targetRaySpace = new XRSpace();
    this.gripSpace = null;
    this.profiles = gamepad ? ['generic-button', 'generic-trigger'] : ['generic-gaze'];
    this.gamepad = gamepad || null;
  }

  function buildInputSources() {
    var list = [];
    try {
      var gps = navigator.getGamepads ? navigator.getGamepads() : [];
      for (var i = 0; i < gps.length; i++) {
        if (gps[i] && gps[i].connected) {
          list.push(new XRInputSource(i === 0 ? 'right' : 'left', 'tracked-pointer', gps[i]));
        }
      }
    } catch (e) {}
    if (list.length === 0) {
      list.push(new XRInputSource('none', 'gaze', null));
    }
    return list;
  }

  function XRFrame(session) {
    this.session = session;
    this.predictedDisplayTime = performance.now ? performance.now() : Date.now();
  }
  XRFrame.prototype.getViewerPose = function(referenceSpace) {
    if (!this.session || this.session._ended) return null;
    var rs = this.session.renderState || {};
    var near = (typeof rs.depthNear === 'number' && rs.depthNear > 0) ? rs.depthNear : 0.1;
    var far = (typeof rs.depthFar === 'number' && rs.depthFar > near) ? rs.depthFar : 1000.0;
    var layer = rs.baseLayer;
    var w = (layer && layer.framebufferWidth) || window.innerWidth || 1280;
    var h = (layer && layer.framebufferHeight) || window.innerHeight || 720;

    var q = getHeadQuat();
    var eyeHeight = (referenceSpace && (referenceSpace._type === 'local-floor' || referenceSpace._type === 'bounded-floor')) ? 1.6 : 0;
    var headT = new XRRigidTransform({ x: 0, y: eyeHeight, z: 0 }, { x: q[0], y: q[1], z: q[2], w: q[3] });

    if (this.session._mode === 'immersive-vr' && window.__vrzStereoSplit) {
      var eyeAspect = Math.max(0.25, (w * 0.5) / Math.max(1, h));
      var fov = 86 * DEG2RAD;
      var proj = perspectiveMat(fov, eyeAspect, near, far);
      var ipdHalf = 0.0315;
      var leftM = mulMat4(headT.matrix, makeMatrixFromPosQuat(-ipdHalf, 0, 0, [0, 0, 0, 1]));
      var rightM = mulMat4(headT.matrix, makeMatrixFromPosQuat(ipdHalf, 0, 0, [0, 0, 0, 1]));
      var lt = Object.create(XRRigidTransform.prototype);
      lt.position = { x: leftM[12], y: leftM[13], z: leftM[14], w: 1 };
      lt.orientation = headT.orientation; lt.matrix = leftM; lt._inverse = null;
      var rt = Object.create(XRRigidTransform.prototype);
      rt.position = { x: rightM[12], y: rightM[13], z: rightM[14], w: 1 };
      rt.orientation = headT.orientation; rt.matrix = rightM; rt._inverse = null;
      return new XRViewerPose(headT, [
        new XRView('left', lt, proj, 0),
        new XRView('right', rt, proj, 1)
      ], true);
    } else {
      var aspect = Math.max(0.25, w / Math.max(1, h));
      var inlineFov = (typeof rs.inlineVerticalFieldOfView === 'number') ? rs.inlineVerticalFieldOfView : (75 * DEG2RAD);
      var p = perspectiveMat(inlineFov, aspect, near, far);
      return new XRViewerPose(headT, [new XRView('none', headT, p, 0)], true);
    }
  };
  XRFrame.prototype.getPose = function(space, baseSpace) {
    if (!space || !baseSpace || !this.session || this.session._ended) return null;
    var q = getHeadQuat();
    var eyeHeight = (baseSpace._type === 'local-floor' || baseSpace._type === 'bounded-floor') ? 1.6 : 0;
    return new XRPose(new XRRigidTransform({ x: 0, y: eyeHeight, z: 0 }, { x: q[0], y: q[1], z: q[2], w: q[3] }), true);
  };

  var currentActiveSession = null;

  function XRSession(mode, options) {
    makeEmitter(this);
    this._mode = mode;
    this._ended = false;
    this._rafSeq = 1;
    this._rafMap = {};
    this.visibilityState = 'visible';
    this.environmentBlendMode = 'opaque';
    this.interactionMode = 'screen-space';
    this.frameRate = 60;
    this.supportedFrameRates = new Float32Array([60]);
    this.preferredReflectionFormat = 'srgba8';
    this.enabledFeatures = ['viewer', 'local', 'local-floor'].concat((options && options.optionalFeatures) || []);
    this.renderState = {
      depthNear: 0.1,
      depthFar: 1000.0,
      inlineVerticalFieldOfView: 75 * DEG2RAD,
      baseLayer: null
    };
    this.inputSources = buildInputSources();
    this.domOverlayState = (options && options.domOverlay && options.domOverlay.root)
      ? { type: 'screen' }
      : null;

    var self = this;
    this._onGamepadChange = function() {
      var oldLen = self.inputSources.length;
      self.inputSources = buildInputSources();
      var ev = new Event('inputsourceschange');
      ev.added = self.inputSources.length >= oldLen ? self.inputSources : [];
      ev.removed = [];
      self.dispatchEvent(ev);
    };
    origAddEventListener.call(window, 'gamepadconnected', this._onGamepadChange);
    origAddEventListener.call(window, 'gamepaddisconnected', this._onGamepadChange);

    if (mode === 'immersive-vr') {
      currentActiveSession = this;
      activeXrSessions++;
      notifyAndroidConsumerState();
      notifyAndroidSessionState(true, mode);
    }
  }
  XRSession.prototype.updateTargetFrameRate = function() { return Promise.resolve(); };
  XRSession.prototype.updateRenderState = function(state) {
    if (!state || this._ended) return;
    if (typeof state.depthNear === 'number') this.renderState.depthNear = state.depthNear;
    if (typeof state.depthFar === 'number') this.renderState.depthFar = state.depthFar;
    if (typeof state.inlineVerticalFieldOfView === 'number') this.renderState.inlineVerticalFieldOfView = state.inlineVerticalFieldOfView;
    if ('baseLayer' in state) this.renderState.baseLayer = state.baseLayer;
    if ('layers' in state) this.renderState.layers = state.layers;
  };
  XRSession.prototype.requestReferenceSpace = function(type) {
    if (this._ended) return Promise.reject(domError('InvalidStateError', 'Session has ended'));
    var allowed = ['viewer', 'local', 'local-floor', 'bounded-floor', 'unbounded'];
    if (allowed.indexOf(type) === -1) {
      return Promise.reject(domError('NotSupportedError', 'Unsupported reference space: ' + type));
    }
    return Promise.resolve(new XRReferenceSpace(type));
  };
  XRSession.prototype.requestAnimationFrame = function(cb) {
    if (this._ended || typeof cb !== 'function') return 0;
    var self = this;
    var id = this._rafSeq++;
    var nativeId = window.requestAnimationFrame(function(ts) {
      if (self._ended || !self._rafMap[id]) return;
      delete self._rafMap[id];
      var frame = new XRFrame(self);
      frame.predictedDisplayTime = ts;
      try { cb(ts, frame); } catch (e) {}
    });
    this._rafMap[id] = nativeId;
    return id;
  };
  XRSession.prototype.cancelAnimationFrame = function(id) {
    var nativeId = this._rafMap[id];
    if (nativeId) {
      window.cancelAnimationFrame(nativeId);
      delete this._rafMap[id];
    }
  };
  XRSession.prototype.end = function() {
    if (this._ended) return Promise.resolve();
    this._ended = true;
    for (var k in this._rafMap) {
      try { window.cancelAnimationFrame(this._rafMap[k]); } catch (e) {}
    }
    this._rafMap = {};
    try { window.removeEventListener('gamepadconnected', this._onGamepadChange); } catch (e) {}
    try { window.removeEventListener('gamepaddisconnected', this._onGamepadChange); } catch (e) {}
    if (this._mode === 'immersive-vr') {
      if (currentActiveSession === this) currentActiveSession = null;
      activeXrSessions = Math.max(0, activeXrSessions - 1);
      notifyAndroidConsumerState();
      notifyAndroidSessionState(false, this._mode);
    }
    var ev = new Event('end');
    ev.session = this;
    this.dispatchEvent(ev);
    return Promise.resolve();
  };

  window.__vrzExitSiteVr = function() {
    try {
      if (currentActiveSession && !currentActiveSession._ended) {
        currentActiveSession.end().catch(function() {});
      }
      if (document.fullscreenElement && document.exitFullscreen) {
        document.exitFullscreen().catch(function() {});
      }
    } catch (e) {}
  };

  window.__vrzTriggerXrSelect = function() {
    if (!currentActiveSession || currentActiveSession._ended) return false;
    var src = currentActiveSession.inputSources[0] || new XRInputSource('none', 'gaze', null);
    var frame = new XRFrame(currentActiveSession);
    ['selectstart', 'select', 'selectend'].forEach(function(evtName) {
      var ev = new Event(evtName);
      ev.frame = frame;
      ev.inputSource = src;
      currentActiveSession.dispatchEvent(ev);
    });
    return true;
  };

  var unsupportedRequired = [
    'hit-test', 'anchors', 'light-estimation', 'hand-tracking',
    'mesh-detection', 'plane-detection', 'depth-sensing', 'camera-access'
  ];

  function XRSystem() {
    makeEmitter(this);
  }
  XRSystem.prototype.isSessionSupported = function(mode) {
    if (mode === 'immersive-vr' || mode === 'inline') return Promise.resolve(true);
    return Promise.resolve(false);
  };
  // Legacy WebXR 2018/2019 draft aliases still checked by AstalaVR / older Three.js / Video.js VR players
  XRSystem.prototype.supportsSession = function(mode) {
    return this.isSessionSupported(mode).then(function(ok) {
      if (!ok) return Promise.reject(domError('NotSupportedError', 'Mode not supported: ' + mode));
    });
  };
  XRSystem.prototype.requestDevice = function() {
    return Promise.resolve(this);
  };
  XRSystem.prototype.requestSession = function(mode, options) {
    if (mode !== 'immersive-vr' && mode !== 'inline') {
      return Promise.reject(domError('NotSupportedError', 'Mode not supported: ' + mode));
    }
    var req = (options && options.requiredFeatures) || [];
    for (var i = 0; i < req.length; i++) {
      if (unsupportedRequired.indexOf(req[i]) !== -1) {
        return Promise.reject(domError('NotSupportedError', 'Feature not supported: ' + req[i]));
      }
    }
    return Promise.resolve(new XRSession(mode, options || {}));
  };

  var polyfillXr = new XRSystem();

  // Publish core WebXR constructors globally for feature detection (Three.js, A-Frame, Video.js VR, etc.)
  if (!window.XRRigidTransform) window.XRRigidTransform = XRRigidTransform;
  if (!window.XRViewport) window.XRViewport = XRViewport;
  if (!window.XRSpace) window.XRSpace = XRSpace;
  if (!window.XRReferenceSpace) window.XRReferenceSpace = XRReferenceSpace;
  if (!window.XRPose) window.XRPose = XRPose;
  if (!window.XRView) window.XRView = XRView;
  if (!window.XRViewerPose) window.XRViewerPose = XRViewerPose;
  if (!window.XRWebGLLayer) window.XRWebGLLayer = XRWebGLLayer;
  if (!window.XRInputSource) window.XRInputSource = XRInputSource;
  if (!window.XRFrame) window.XRFrame = XRFrame;
  if (!window.XRSession) window.XRSession = XRSession;
  if (!window.XRSystem) window.XRSystem = XRSystem;

  if (!nativeXr) {
    try {
      Object.defineProperty(navigator, 'xr', {
        get: function() { return polyfillXr; },
        configurable: true
      });
    } catch (e) {
      try { navigator.xr = polyfillXr; } catch (e2) {}
    }
  } else {
    // Wrap existing Chromium WebView stub if native immersive-vr reports false
    try {
      var origSupported = nativeXr.isSessionSupported.bind(nativeXr);
      var origRequest = nativeXr.requestSession.bind(nativeXr);
      nativeXr.isSessionSupported = function(mode) {
        if (mode === 'immersive-vr' || mode === 'inline') {
          return origSupported(mode).then(function(ok) { return ok ? true : polyfillXr.isSessionSupported(mode); }, function() { return polyfillXr.isSessionSupported(mode); });
        }
        return origSupported(mode);
      };
      nativeXr.requestSession = function(mode, opts) {
        if (mode === 'immersive-vr' || mode === 'inline') {
          return origRequest(mode, opts).catch(function() { return polyfillXr.requestSession(mode, opts); });
        }
        return origRequest(mode, opts);
      };
    } catch (e) {}
  }

  // ---- Legacy WebVR 1.1 compatibility (navigator.getVRDisplays) for older 360° players ----
  if (typeof navigator.getVRDisplays !== 'function') {
    var display = {
      isConnected: true,
      isPresenting: false,
      displayId: 1,
      displayName: 'PlayerVRZ Virtual Headset',
      depthNear: 0.1,
      depthFar: 1000.0,
      capabilities: {
        canPresent: true,
        hasExternalDisplay: false,
        hasOrientation: true,
        hasPosition: false,
        maxLayers: 1
      },
      _layers: [],
      getEyeParameters: function(which) {
        var w = Math.floor((window.innerWidth || 1280) * (window.__vrzStereoSplit ? 0.5 : 1));
        var h = window.innerHeight || 720;
        return {
          offset: [which === 'right' ? 0.0315 : -0.0315, 0, 0],
          fieldOfView: { upDegrees: 43, downDegrees: 43, leftDegrees: 43, rightDegrees: 43 },
          renderWidth: Math.max(1, w),
          renderHeight: Math.max(1, h)
        };
      },
      getPose: function() {
        return {
          timestamp: performance.now ? performance.now() : Date.now(),
          position: [0, 0, 0],
          linearVelocity: null,
          linearAcceleration: null,
          orientation: getHeadQuat(),
          angularVelocity: null,
          angularAcceleration: null
        };
      },
      getFrameData: function(frameData) {
        if (!frameData) return false;
        var q = getHeadQuat();
        var headM = makeMatrixFromPosQuat(0, 0, 0, q);
        var viewM = invertRigidMatrix(headM);
        var w = (window.innerWidth || 1280) * (window.__vrzStereoSplit ? 0.5 : 1);
        var h = window.innerHeight || 720;
        var proj = perspectiveMat(86 * DEG2RAD, Math.max(0.25, w / Math.max(1, h)), this.depthNear, this.depthFar);
        frameData.timestamp = performance.now ? performance.now() : Date.now();
        frameData.leftViewMatrix = viewM;
        frameData.rightViewMatrix = viewM;
        frameData.leftProjectionMatrix = proj;
        frameData.rightProjectionMatrix = proj;
        frameData.pose = this.getPose();
        return true;
      },
      resetPose: function() { window.__vrzResetXrPose(); },
      requestPresent: function(layers) {
        this._layers = layers || [];
        if (!this.isPresenting) {
          this.isPresenting = true;
          activeVrDisplays++;
          notifyAndroidConsumerState();
          notifyAndroidSessionState(true, 'webvr-1.1');
          var ev = new Event('vrdisplaypresentchange');
          ev.display = this;
          window.dispatchEvent(ev);
        }
        return Promise.resolve();
      },
      exitPresent: function() {
        if (this.isPresenting) {
          this.isPresenting = false;
          this._layers = [];
          activeVrDisplays = Math.max(0, activeVrDisplays - 1);
          notifyAndroidConsumerState();
          notifyAndroidSessionState(false, 'webvr-1.1');
          var ev = new Event('vrdisplaypresentchange');
          ev.display = this;
          window.dispatchEvent(ev);
        }
        return Promise.resolve();
      },
      requestAnimationFrame: function(cb) { return window.requestAnimationFrame(cb); },
      cancelAnimationFrame: function(id) { return window.cancelAnimationFrame(id); },
      submitFrame: function() {},
      getLayers: function() { return this._layers; }
    };

    if (!window.VRFrameData) {
      window.VRFrameData = function() {
        this.timestamp = 0;
        this.leftProjectionMatrix = new Float32Array(16);
        this.leftViewMatrix = new Float32Array(16);
        this.rightProjectionMatrix = new Float32Array(16);
        this.rightViewMatrix = new Float32Array(16);
        this.pose = null;
      };
    }

    navigator.getVRDisplays = function() {
      return Promise.resolve([display]);
    };
  }
})();
""".trimIndent()
    }

    /**
     * Pushes live head orientation angles to the WebXR/WebVR/DeviceOrientation polyfill.
     */
    fun pushHeadPose(webView: WebView?, yawDeg: Float, pitchDeg: Float, rollDeg: Float) {
        if (webView == null) return
        val js = String.format(
            Locale.US,
            "if(window.__vrzSetHeadPose)window.__vrzSetHeadPose(%.2f,%.2f,%.2f);",
            yawDeg, pitchDeg, rollDeg
        )
        webView.evaluateJavascript(js, null)
    }

    fun pushStereoSplit(webView: WebView?, stereoSplit: Boolean) {
        webView?.evaluateJavascript(
            "if(window.__vrzSetStereoSplit)window.__vrzSetStereoSplit($stereoSplit);",
            null
        )
    }

    fun triggerSelect(webView: WebView?) {
        webView?.evaluateJavascript(
            "if(window.__vrzTriggerXrSelect)window.__vrzTriggerXrSelect();",
            null
        )
    }

    fun exitSiteVr(webView: WebView?) {
        webView?.evaluateJavascript(
            "if(window.__vrzExitSiteVr)window.__vrzExitSiteVr();",
            null
        )
    }

    @SuppressLint("RequiresFeature")
    fun installDocumentStartScript(webView: WebView, defaultStereoSplit: Boolean, skipDedicatedHosts: Boolean = false) {
        runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                WebViewCompat.addDocumentStartJavaScript(
                    webView,
                    buildInitScript(defaultStereoSplit, skipDedicatedHosts = skipDedicatedHosts),
                    setOf("*")
                )
            }
        }
    }
}
