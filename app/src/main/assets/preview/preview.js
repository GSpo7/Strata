(function () {
    "use strict";

    var scrollKey = "strata-scroll:";

    function currentKey() {
        var path = document.documentElement.getAttribute("data-path");
        return scrollKey + (path || location.href);
    }

    function save() {
        try {
            window.localStorage.setItem(currentKey(), String(Math.round(window.scrollY)));
        } catch (e) {
            /* storage may be unavailable in private mode */
        }
    }

    function restore() {
        try {
            var value = window.localStorage.getItem(currentKey());
            if (value) {
                window.scrollTo(0, parseInt(value, 10) || 0);
            }
        } catch (e) {
            /* ignore */
        }
    }

    var pending = null;

    window.addEventListener(
        "scroll",
        function () {
            if (pending) {
                return;
            }
            pending = window.setTimeout(function () {
                pending = null;
                save();
            }, 200);
        },
        { passive: true }
    );

    function blockNear(line) {
        var blocks = document.querySelectorAll("[data-source-start]");
        var best = null;
        for (var i = 0; i < blocks.length; i++) {
            var start = parseInt(blocks[i].getAttribute("data-source-start"), 10);
            if (isNaN(start)) {
                continue;
            }
            if (start <= line) {
                best = blocks[i];
            } else {
                break;
            }
        }
        return best;
    }

    window.__strataScrollToLine = function (line) {
        var target = blockNear(line);
        if (target) {
            window.scrollTo({ top: target.getBoundingClientRect().top + window.scrollY - 8, behavior: "smooth" });
            return true;
        }
        return false;
    };

    window.__strataCurrentHeading = function () {
        var headings = document.querySelectorAll("h1[id], h2[id], h3[id], h4[id], h5[id], h6[id]");
        var found = "";
        for (var i = 0; i < headings.length; i++) {
            var top = headings[i].getBoundingClientRect().top;
            if (top <= 96) {
                found = headings[i].id;
            } else {
                break;
            }
        }
        return found;
    };

    window.__strataScrollToAnchor = function (id) {
        var element = document.getElementById(id);
        if (element) {
            element.scrollIntoView({ behavior: "smooth", block: "start" });
            return true;
        }
        return false;
    };

    window.__strataVisibleLine = function () {
        var blocks = document.querySelectorAll("[data-source-start]");
        var line = 1;
        for (var i = 0; i < blocks.length; i++) {
            var rect = blocks[i].getBoundingClientRect();
            if (rect.bottom < 48) {
                var value = parseInt(blocks[i].getAttribute("data-source-start"), 10);
                if (!isNaN(value)) {
                    line = value;
                }
            } else {
                break;
            }
        }
        return line;
    };

    window.__strataFindText = function (text) {
        if (!text) {
            return false;
        }
        window.getSelection().removeAllRanges();
        return window.find(text, false, false, true, false, false, false);
    };

    document.addEventListener("click", function (event) {
        var anchor = event.target.closest && event.target.closest("a");
        if (!anchor) {
            return;
        }
        var href = anchor.getAttribute("href") || "";
        if (href.charAt(0) === "#") {
            event.preventDefault();
            window.__strataScrollToAnchor(href.substring(1));
        }
    });

    restore();
})();
