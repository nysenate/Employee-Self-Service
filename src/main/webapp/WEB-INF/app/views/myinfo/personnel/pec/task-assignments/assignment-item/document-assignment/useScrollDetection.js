import { useEffect, useState } from "react";

/**
 * Returns true once the page has been scrolled to the bottom while isEnabled is true,
 * and stays true until isEnabled turns false.
 * @param {boolean} isEnabled
 * @returns {boolean}
 */
export default function useScrollDetection(isEnabled) {
  const [hasReachedBottom, setHasReachedBottom] = useState(false);

  const onScrollHandler = (e) => {
    const windowHeight = window.innerHeight;
    const body = document.body;
    const html = document.documentElement;
    const docHeight = Math.max(
      body.scrollHeight,
      body.offsetHeight,
      html.clientHeight,
      html.scrollHeight,
      html.offsetHeight,
    );
    const scrollHeight = windowHeight + window.scrollY;
    const atBottom = docHeight - scrollHeight < 5;
    if (atBottom) setHasReachedBottom(true);
  };

  useEffect(() => {
    if (!isEnabled) return;
    document.addEventListener("scroll", onScrollHandler);
    return () => {
      document.removeEventListener("scroll", onScrollHandler);
      setHasReachedBottom(false);
    };
  }, [isEnabled]);

  return isEnabled && hasReachedBottom;
}
