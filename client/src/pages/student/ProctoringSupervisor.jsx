import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { reportProctoringEvent } from '../../services/studentService';

const EVENT_LABELS = {
  TAB_SWITCH: 'Tab switch detected',
  WINDOW_BLUR: 'Window lost focus',
  FULLSCREEN_EXIT: 'Fullscreen exited',
  CAMERA_STOPPED: 'Camera stream stopped',
  SUSPICIOUS_MOVEMENT: 'Suspicious movement detected',
};

export default function ProctoringSupervisor({ attemptId, settings, released = false, children }) {
  // This wrapper watches exam behavior during an active attempt. It reports
  // tab switches, window blur, fullscreen exit, camera stop, and movement.
  const navigate = useNavigate();
  const [warnings, setWarnings] = useState(0);
  const [warning, setWarning] = useState(null);
  const [cameraError, setCameraError] = useState('');
  const [autoSubmitted, setAutoSubmitted] = useState(false);
  const [stream, setStream] = useState(null);
  const streamRef = useRef(null);
  const lastEventAt = useRef({});
  const warningsRef = useRef(0);
  const hiddenAtRef = useRef(null);
  const blurredAtRef = useRef(null);
  const submittingRef = useRef(false);
  const releasingRef = useRef(false);
  const maxWarnings = settings?.maxWarnings || 3;
  const cameraEnabled = Boolean(settings?.cameraEnabled);

  const releaseResources = () => {
    // Stop camera and fullscreen when the exam ends or is auto-submitted.
    releasingRef.current = true;
    streamRef.current?.getTracks().forEach((track) => {
      if (track.readyState !== 'ended') {
        track.stop();
      }
    });
    streamRef.current = null;
    setStream(null);
    if (document.fullscreenElement && document.exitFullscreen) {
      document.exitFullscreen().catch(() => {});
    }
  };

  const fireEvent = async (eventType, detail = '') => {
    // Send one warning event to the backend. Repeated events are throttled so
    // the same action does not create too many warnings.
    if (!attemptId || submittingRef.current || releasingRef.current || released) return;
    const now = Date.now();
    if (lastEventAt.current[eventType] && now - lastEventAt.current[eventType] < 3000) {
      return;
    }
    lastEventAt.current[eventType] = now;

    const nextWarnings = warningsRef.current + 1;
    warningsRef.current = nextWarnings;
    setWarnings(nextWarnings);
    setWarning(EVENT_LABELS[eventType] || eventType);

    try {
      const response = await reportProctoringEvent(attemptId, eventType, nextWarnings, detail);
      if (response.result?.action === 'submit') {
        submittingRef.current = true;
        releaseResources();
        setAutoSubmitted(true);
      }
    } catch {
      setWarning('Unable to report proctoring event');
    }
  };

  useEffect(() => {
    warningsRef.current = warnings;
  }, [warnings]);

  useEffect(() => {
    // Browser-level monitoring: fullscreen, tab visibility, copy/paste, and
    // focus/blur are treated as proctoring signals.
    if (released) {
      releaseResources();
      return undefined;
    }
    if (!attemptId) return undefined;
    releasingRef.current = false;
    const prevent = (event) => event.preventDefault();
    const handleVisibility = () => {
      if (document.hidden) {
        hiddenAtRef.current = Date.now();
      } else if (hiddenAtRef.current) {
        const seconds = Math.round((Date.now() - hiddenAtRef.current) / 1000);
        hiddenAtRef.current = null;
        fireEvent('TAB_SWITCH', `hidden for ${seconds}s`);
      }
    };
    const handleBlur = () => {
      blurredAtRef.current = Date.now();
    };
    const handleFocus = () => {
      if (!blurredAtRef.current) return;
      const seconds = Math.round((Date.now() - blurredAtRef.current) / 1000);
      blurredAtRef.current = null;
      fireEvent('WINDOW_BLUR', `blurred for ${seconds}s`);
    };
    const handleFullscreen = () => {
      if (!document.fullscreenElement && !releasingRef.current) fireEvent('FULLSCREEN_EXIT');
    };

    document.documentElement.requestFullscreen?.().catch(() => {});
    document.addEventListener('visibilitychange', handleVisibility);
    window.addEventListener('blur', handleBlur);
    window.addEventListener('focus', handleFocus);
    document.addEventListener('fullscreenchange', handleFullscreen);
    document.addEventListener('contextmenu', prevent);
    document.addEventListener('copy', prevent);
    document.addEventListener('paste', prevent);

    return () => {
      document.removeEventListener('visibilitychange', handleVisibility);
      window.removeEventListener('blur', handleBlur);
      window.removeEventListener('focus', handleFocus);
      document.removeEventListener('fullscreenchange', handleFullscreen);
      document.removeEventListener('contextmenu', prevent);
      document.removeEventListener('copy', prevent);
      document.removeEventListener('paste', prevent);
      releaseResources();
    };
  }, [attemptId, released]);

  useEffect(() => {
    // Camera monitoring starts only when the admin setting enables it.
    if (released || !attemptId || !cameraEnabled) return undefined;
    if (!window.isSecureContext) {
      setCameraError('Camera is blocked because this page is not secure. Use HTTPS, localhost, or mark this local origin as secure in your mobile browser for testing.');
      fireEvent('CAMERA_STOPPED', 'camera blocked: insecure context');
      return undefined;
    }
    if (!navigator.mediaDevices?.getUserMedia) {
      setCameraError('Camera is not available in this browser. Open the exam in Chrome, Edge, or Safari and allow camera permission.');
      fireEvent('CAMERA_STOPPED', 'camera API unavailable');
      return undefined;
    }
    let activeStream;
    let cancelled = false;
    setCameraError('');
    navigator.mediaDevices
      .getUserMedia({ video: { facingMode: 'user' }, audio: false })
      .then((mediaStream) => {
        if (cancelled || releasingRef.current) {
          mediaStream.getTracks().forEach((track) => track.stop());
          return;
        }
        activeStream = mediaStream;
        streamRef.current = mediaStream;
        setStream(mediaStream);
        mediaStream.getVideoTracks().forEach((track) => {
          track.addEventListener('ended', () => {
            if (!releasingRef.current) fireEvent('CAMERA_STOPPED');
          });
        });
      })
      .catch((error) => {
        const reason = error?.name === 'NotAllowedError'
          ? 'Camera permission was denied. Allow camera access for this site and reload the exam.'
          : 'Camera could not start on this device. Check browser permission and camera availability.';
        setCameraError(reason);
        fireEvent('CAMERA_STOPPED', `camera error: ${error?.name || 'unknown'}`);
      });

    return () => {
      cancelled = true;
      activeStream?.getTracks().forEach((track) => track.stop());
      if (streamRef.current === activeStream) {
        streamRef.current = null;
        setStream(null);
      }
    };
  }, [attemptId, cameraEnabled, released]);

  useEffect(() => {
    // Lightweight frame comparison estimates suspicious movement from the camera.
    if (released || !attemptId || !cameraEnabled || !stream) return undefined;

    let cancelled = false;
    let previousFrame = null;
    let movementFrames = 0;
    let intervalId = null;
    const video = document.createElement('video');
    const canvas = document.createElement('canvas');
    const context = canvas.getContext('2d', { willReadFrequently: true });

    canvas.width = 96;
    canvas.height = 72;
    video.muted = true;
    video.playsInline = true;
    video.srcObject = stream;

    const analyseFrame = () => {
      if (cancelled || !context || video.readyState < 2) return;
      context.drawImage(video, 0, 0, canvas.width, canvas.height);
      const currentFrame = context.getImageData(0, 0, canvas.width, canvas.height).data;

      if (!previousFrame) {
        previousFrame = new Uint8ClampedArray(currentFrame);
        return;
      }

      let changedPixels = 0;
      let sampledPixels = 0;
      for (let index = 0; index < currentFrame.length; index += 16) {
        const diff =
          Math.abs(currentFrame[index] - previousFrame[index])
          + Math.abs(currentFrame[index + 1] - previousFrame[index + 1])
          + Math.abs(currentFrame[index + 2] - previousFrame[index + 2]);
        if (diff > 90) {
          changedPixels += 1;
        }
        sampledPixels += 1;
      }

      previousFrame = new Uint8ClampedArray(currentFrame);
      const changedRatio = sampledPixels ? changedPixels / sampledPixels : 0;
      if (changedRatio > 0.22) {
        movementFrames += 1;
      } else {
        movementFrames = 0;
      }

      if (movementFrames >= 2) {
        movementFrames = 0;
        fireEvent('SUSPICIOUS_MOVEMENT', `camera movement ${(changedRatio * 100).toFixed(0)}%`);
      }
    };

    video.onloadedmetadata = () => {
      video.play().catch(() => {});
      intervalId = window.setInterval(analyseFrame, 900);
    };

    return () => {
      cancelled = true;
      if (intervalId) {
        window.clearInterval(intervalId);
      }
      video.srcObject = null;
    };
  }, [attemptId, cameraEnabled, released, stream]);

  return (
    <>
      {warning && (
        <div className="fixed left-4 right-4 top-16 z-40 rounded-md bg-red-600 px-4 py-3 text-white shadow-lg md:left-1/2 md:right-auto md:w-[520px] md:-translate-x-1/2">
          Warning {warnings} of {maxWarnings}: {warning}
        </div>
      )}

      {cameraEnabled && stream && <CameraPreview stream={stream} />}

      {cameraEnabled && cameraError && (
        <div className="fixed bottom-4 left-4 right-4 z-40 rounded-md border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900 shadow-lg md:right-auto md:w-[520px]">
          {cameraError}
        </div>
      )}

      {children}

      {autoSubmitted && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4">
          <div className="w-full max-w-md rounded-md bg-white p-6 shadow-lg">
            <h3 className="text-lg font-semibold">Auto-submitted</h3>
            <p className="mt-2 text-sm text-slate-600">
              You have been auto-submitted due to suspicious activity.
            </p>
            <button
              onClick={() => navigate(`/student/attempts/${attemptId}/result`)}
              className="mt-5 w-full bg-red-600 text-white hover:bg-red-700"
            >
              View result
            </button>
          </div>
        </div>
      )}
    </>
  );
}

function CameraPreview({ stream }) {
  const videoRef = useRef(null);

  useEffect(() => {
    if (videoRef.current) {
      videoRef.current.srcObject = stream;
    }
    return () => {
      if (videoRef.current) {
        videoRef.current.srcObject = null;
      }
    };
  }, [stream]);

  return (
    <div className="fixed bottom-4 right-4 z-30 overflow-hidden rounded-md border border-slate-700 bg-black shadow-lg">
      <video ref={videoRef} autoPlay muted playsInline className="h-28 w-40 object-cover" />
    </div>
  );
}
