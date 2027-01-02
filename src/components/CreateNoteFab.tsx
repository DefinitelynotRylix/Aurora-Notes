import React, { useState, useRef, useEffect } from 'react';
import { motion, AnimatePresence } from 'framer-motion';
import { Plus } from 'lucide-react';

interface CreateNoteFabProps {
  buttonRef: React.RefObject<HTMLButtonElement | null>;
  isPerformanceMode: boolean;
  compactLandscape: boolean;
  hasPendingUndo: boolean;
  onCreate: (e: React.MouseEvent) => void;
}

export const CreateNoteFab: React.FC<CreateNoteFabProps> = ({
  buttonRef,
  isPerformanceMode,
  compactLandscape,
  hasPendingUndo,
  onCreate,
}) => {
  const [ripples, setRipples] = useState<number[]>([]);
  const [iconSpin, setIconSpin] = useState<number>(0);
  const timersRef = useRef<number[]>([]);

  useEffect(() => {
    return () => {
      for (const id of timersRef.current) {
        window.clearTimeout(id);
      }
      timersRef.current = [];
    };
  }, []);

  const handleClick = (e: React.MouseEvent<HTMLButtonElement>) => {
    if (!isPerformanceMode) {
      const id = Date.now() + Math.random();
      setRipples((prev) => [...prev.slice(-2), id]);
      setIconSpin((prev) => prev + 90);
      const t = window.setTimeout(() => {
        setRipples((prev) => prev.filter((item) => item !== id));
      }, 520);
      timersRef.current.push(t);
    }
    onCreate(e);
  };

  const sizePosClass = compactLandscape
    ? hasPendingUndo
      ? 'bottom-[68px] right-3 w-11 h-11'
      : 'bottom-2.5 right-3 w-11 h-11'
    : hasPendingUndo
      ? 'bottom-[134px] right-4 sm:bottom-8 sm:right-8 w-14 h-14'
      : 'bottom-24 right-4 sm:bottom-8 sm:right-8 w-14 h-14';

  const surfaceClass = isPerformanceMode
    ? 'bg-[#6929F5] dark:bg-[#8347F0] shadow-[0_2px_6px_rgba(30,26,36,0.20)] hover:bg-[#5925DC] dark:hover:bg-[#7839EE]'
    : 'bg-gradient-to-br from-[#6929F5] via-[#7B35E8] to-[#B86BFF] dark:from-[#6929F5] dark:via-[#7B35E8] dark:to-[#B86BFF] shadow-[0_6px_18px_-4px_rgba(105,41,245,0.42)] dark:shadow-[0_8px_22px_-4px_rgba(105,41,245,0.52)] hover:shadow-[0_10px_26px_-4px_rgba(105,41,245,0.58)]';

  return (
    <motion.button
      ref={buttonRef}
      type="button"
      onClick={handleClick}
      whileHover={{ scale: 1.09, y: -2 }}
      whileTap={{ scale: 0.88, y: 1 }}
      transition={{
        type: 'spring',
        stiffness: 460,
        damping: 22,
        mass: 0.72,
      }}
      aria-label="Create note"
      data-testid="fab-create-note"
      className={`fixed z-40 rounded-full text-white border-0 flex items-center justify-center cursor-pointer overflow-visible group ${surfaceClass} ${sizePosClass}`}
    >
      {/* Expanding purple ring ripple burst on click */}
      {!isPerformanceMode && (
        <AnimatePresence>
          {ripples.map((id) => (
            <motion.span
              key={id}
              aria-hidden="true"
              initial={{ scale: 0.88, opacity: 0.65 }}
              animate={{ scale: 1.9, opacity: 0 }}
              exit={{ opacity: 0 }}
              transition={{ duration: 0.48, ease: [0.16, 1, 0.3, 1] }}
              className="pointer-events-none absolute inset-0 rounded-full border-2 border-[#B86BFF]/85"
            />
          ))}
        </AnimatePresence>
      )}

      <motion.span
        animate={{ rotate: iconSpin }}
        transition={{ type: 'spring', stiffness: 420, damping: 22 }}
        className="relative z-10 flex items-center justify-center"
      >
        <Plus
          className={`${
            compactLandscape ? 'w-5 h-5' : 'w-7 h-7'
          } stroke-[2.5] transition-transform duration-300 group-hover:rotate-90`}
        />
      </motion.span>
    </motion.button>
  );
};
