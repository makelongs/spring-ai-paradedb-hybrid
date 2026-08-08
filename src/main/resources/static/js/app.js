(function () {
    'use strict';

    const API_BASE = window.location.origin + '/api';

    let chatMode = 'HYBRID';
    let chatStreaming = false;

    document.addEventListener('DOMContentLoaded', function () {
        document.getElementById('searchBtn').addEventListener('click', doSearch);
        document.getElementById('queryInput').addEventListener('keydown', function (e) {
            if (e.key === 'Enter') doSearch();
        });
        document.getElementById('fabBtn').addEventListener('click', toggleChatPanel);
        document.getElementById('fabOverlay').addEventListener('click', toggleChatPanel);
        document.getElementById('chatPanelClose').addEventListener('click', toggleChatPanel);
        document.getElementById('chatModeSelect').addEventListener('change', function (e) {
            changeChatMode(e.target.value);
        });
        document.getElementById('chatPanelSend').addEventListener('click', sendPanelMessage);

        const input = document.getElementById('chatPanelInput');
        if (input) {
            input.addEventListener('keydown', function (e) {
                if (e.key === 'Enter' && !e.shiftKey) {
                    e.preventDefault();
                    sendPanelMessage();
                }
            });
            input.addEventListener('input', autoResizePanelInput);
        }
    });

    // ==================== 检索对比 ====================

    function doSearch() {
        const query = document.getElementById('queryInput').value.trim();
        if (!query) return;

        const btn = document.getElementById('searchBtn');
        btn.disabled = true;
        btn.textContent = '检索中...';

        hideElements();
        showLoading();

        fetch(API_BASE + '/search/compare?q=' + encodeURIComponent(query))
            .then(function (r) {
                if (!r.ok) throw new Error('HTTP ' + r.status);
                return r.json();
            })
            .then(renderResults)
            .catch(function (err) {
                document.getElementById('resultsGrid').innerHTML =
                    '<div class="result-column"><div class="state-error">请求失败: ' + err.message + '</div></div>';
            })
            .finally(function () {
                btn.disabled = false;
                btn.textContent = '检索';
            });
    }

    function hideElements() {
        document.getElementById('statsRow').style.display = 'none';
        document.getElementById('chartSection').style.display = 'none';
    }

    function showLoading() {
        document.getElementById('resultsGrid').innerHTML =
            Array(3).fill(
                '<div class="result-column"><div class="state-loading">' +
                '<div class="spinner"></div><p>加载中...</p></div></div>'
            ).join('');
    }

    function renderResults(data) {
        const vec = data.vector || {};
        const bm25 = data.bm25 || {};
        const hybrid = data.hybrid || {};

        renderStats(vec, bm25, hybrid);
        renderChart(vec.costMs || 0, bm25.costMs || 0, hybrid.costMs || 0);
        renderColumns(vec, bm25, hybrid);
    }

    function renderStats(vec, bm25, hybrid) {
        document.getElementById('statsRow').style.display = 'grid';
        document.getElementById('vecCost').textContent = vec.costMs ?? '-';
        document.getElementById('vecTotal').textContent = vec.total ?? 0;
        document.getElementById('bm25Cost').textContent = bm25.costMs ?? '-';
        document.getElementById('bm25Total').textContent = bm25.total ?? 0;
        document.getElementById('hybridCost').textContent = hybrid.costMs ?? '-';
        document.getElementById('hybridTotal').textContent = hybrid.total ?? 0;
    }

    function renderChart(vecMs, bm25Ms, hybridMs) {
        document.getElementById('chartSection').style.display = 'block';
        const max = Math.max(vecMs, bm25Ms, hybridMs, 1);

        document.getElementById('barChart').innerHTML =
            barRow('向量', vecMs, max, 'vector') +
            barRow('BM25', bm25Ms, max, 'bm25') +
            barRow('混合', hybridMs, max, 'hybrid');
    }

    function barRow(label, ms, max, cls) {
        const pct = Math.max(5, (ms / max * 100));
        return '<div class="bar-row">' +
            '<div class="bar-label">' + label + '</div>' +
            '<div class="bar-track">' +
            '<div class="bar-fill ' + cls + '" style="width:' + pct.toFixed(1) + '%">' + ms + ' 毫秒</div>' +
            '</div></div>';
    }

    function renderColumns(vec, bm25, hybrid) {
        const vecMap = buildIdMap(vec.results);
        const bm25Map = buildIdMap(bm25.results);

        document.getElementById('resultsGrid').innerHTML =
            renderColumn('vector', '向量检索', vec, {}) +
            renderColumn('bm25', 'BM25 检索', bm25, {}) +
            renderColumn('hybrid', '混合检索', hybrid, { vecMap: vecMap, bm25Map: bm25Map });
    }

    function buildIdMap(results) {
        const map = new Map();
        (results || []).forEach(function (r) { map.set(r.id, r.rank); });
        return map;
    }

    function buildBadges(cls, hit, idSets) {
        let badges = '';

        if (cls === 'hybrid') {
            const vecRank = idSets.vecMap ? idSets.vecMap.get(hit.id) : undefined;
            const bm25Rank = idSets.bm25Map ? idSets.bm25Map.get(hit.id) : undefined;

            if (vecRank !== undefined && bm25Rank !== undefined) {
                badges += '<span class="badge badge-from-both">两路命中</span>';
                badges += '<span class="badge badge-rank">向#' + vecRank + ' B#' + bm25Rank + '</span>';
            } else if (vecRank !== undefined) {
                badges += '<span class="badge badge-from-vector">仅向量</span>';
                badges += '<span class="badge badge-rank">向#' + vecRank + '</span>';
            } else if (bm25Rank !== undefined) {
                badges += '<span class="badge badge-from-bm25">仅BM25</span>';
                badges += '<span class="badge badge-rank">B#' + bm25Rank + '</span>';
            } else {
                badges += '<span class="badge badge-from-none">新增</span>';
            }
        }

        return badges;
    }

    function renderColumn(cls, title, result, idSets) {
        const results = result.results || [];
        const costMs = result.costMs ?? 0;
        const total = result.total ?? 0;

        let hitsHtml;
        if (results.length === 0) {
            hitsHtml = '<div class="state-empty">无结果</div>';
        } else {
            hitsHtml = results.map(function (hit) {
                const badges = buildBadges(cls, hit, idSets);
                const score = hit.score !== undefined ? hit.score.toFixed(6) : '-';
                return '<div class="hit-item">' +
                    '<div class="hit-header">' +
                    '<span class="hit-rank">#' + hit.rank + badges + '</span>' +
                    '<span class="hit-score">' + score + '</span>' +
                    '</div>' +
                    '<div class="hit-content">' + escapeHtml(hit.content) + '</div>' +
                    '</div>';
            }).join('');
        }

        return '<div class="result-column">' +
            '<div class="column-header ' + cls + '">' +
            '<span class="col-title"><span class="col-dot"></span>' + title + '</span>' +
            '<span class="col-meta">' + total + ' 条 &middot; ' + costMs + ' 毫秒</span>' +
            '</div>' +
            '<div class="hit-list">' + hitsHtml + '</div>' +
            '</div>';
    }

    function escapeHtml(str) {
        if (!str) return '';
        return str
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;');
    }

    // ==================== AI 问答面板 ====================

    function toggleChatPanel() {
        const panel = document.getElementById('chatPanel');
        const overlay = document.getElementById('fabOverlay');
        const btn = document.getElementById('fabBtn');
        const isOpen = panel.classList.contains('chat-panel-open');

        if (isOpen) {
            panel.classList.remove('chat-panel-open');
            overlay.style.display = 'none';
            btn.classList.remove('fab-active');
        } else {
            panel.classList.add('chat-panel-open');
            overlay.style.display = 'block';
            btn.classList.add('fab-active');
            const input = document.getElementById('chatPanelInput');
            if (input) setTimeout(function () { input.focus(); }, 250);

            const queryInput = document.getElementById('queryInput');
            if (queryInput && queryInput.value.trim() && !input.value) {
                input.value = queryInput.value.trim();
                autoResizePanelInput();
            }
        }
    }

    function changeChatMode(mode) {
        chatMode = mode;
    }

    function autoResizePanelInput() {
        const input = document.getElementById('chatPanelInput');
        input.style.height = 'auto';
        input.style.height = Math.min(input.scrollHeight, 120) + 'px';
    }

    function sendPanelMessage() {
        if (chatStreaming) return;
        const input = document.getElementById('chatPanelInput');
        const question = input.value.trim();
        if (!question) return;

        chatStreaming = true;
        setPanelSendButton(true);

        addPanelUserMessage(question);
        input.value = '';
        autoResizePanelInput();

        const assistantMsg = addPanelAssistantMessage('');

        const url = API_BASE + '/chat/stream?question=' + encodeURIComponent(question) + '&mode=' + chatMode;
        const startTime = Date.now();
        let fullText = '';
        let buffer = '';
        let currentEvent = 'content';

        fetch(url).then(function (response) {
            if (!response.ok) throw new Error('HTTP ' + response.status);
            const reader = response.body.getReader();
            const decoder = new TextDecoder();

            function processBuffer() {
                const lines = buffer.split('\n');
                buffer = lines.pop();
                let eventData = '';

                for (let i = 0; i < lines.length; i++) {
                    const line = lines[i].replace(/\r$/, '');
                    if (line === '') {
                        if (eventData.length > 0) {
                            handleSSEEvent(currentEvent, eventData, assistantMsg);
                            eventData = '';
                            currentEvent = 'content';
                        }
                    } else if (line.indexOf('event: ') === 0) {
                        currentEvent = line.substring(7).trim();
                    } else if (line.indexOf('event:') === 0) {
                        currentEvent = line.substring(6).trim();
                    } else if (line.indexOf('data: ') === 0) {
                        eventData += line.substring(6);
                    } else if (line.indexOf('data:') === 0) {
                        eventData += line.substring(5);
                    }
                }
                if (eventData.length > 0) {
                    handleSSEEvent(currentEvent, eventData, assistantMsg);
                    currentEvent = 'content';
                }
            }

            function handleSSEEvent(eventType, data, handle) {
                if (eventType === 'documents') {
                    try {
                        const parsed = JSON.parse(data);
                        const docs = parsed.documents || [];
                        if (docs.length > 0) {
                            addRetrievedDocsSection(handle.msg, docs);
                        }
                    } catch (e) {
                        // ignore parse error
                    }
                } else if (eventType === 'content') {
                    if (data !== '[DONE]') {
                        fullText += data;
                        updatePanelAssistantMessage(handle, fullText);
                    }
                }
            }

            function read() {
                reader.read().then(function (result) {
                    if (result.done) {
                        if (buffer.length > 0) {
                            buffer += '\n\n';
                            processBuffer();
                        }
                        finalizePanelMessage(assistantMsg, fullText, startTime);
                        return;
                    }
                    buffer += decoder.decode(result.value, { stream: true });
                    processBuffer();
                    read();
                }).catch(function (err) {
                    finalizePanelMessage(assistantMsg, fullText, startTime, err);
                });
            }
            read();
        }).catch(function (err) {
            finalizePanelMessage(assistantMsg, fullText, startTime, err);
        });
    }

    function setPanelSendButton(disabled) {
        const btn = document.getElementById('chatPanelSend');
        if (disabled) {
            btn.disabled = true;
            btn.style.opacity = '0.6';
        } else {
            btn.disabled = false;
            btn.style.opacity = '1';
        }
    }

    function addPanelUserMessage(text) {
        const container = document.getElementById('chatPanelMessages');
        const msg = document.createElement('div');
        msg.className = 'chat-msg chat-msg-user';
        msg.innerHTML = '<div class="chat-msg-text">' + escapeHtml(text) + '</div>';
        container.appendChild(msg);
        container.scrollTop = container.scrollHeight;
    }

    function addPanelAssistantMessage(initialText) {
        const container = document.getElementById('chatPanelMessages');
        const msg = document.createElement('div');
        msg.className = 'chat-msg chat-msg-assistant';

        const bubble = document.createElement('div');
        bubble.className = 'chat-msg-text markdown-body';

        const textDiv = document.createElement('div');
        textDiv.className = 'msg-text-content';
        textDiv.innerHTML = safeMarkdown(initialText);
        bubble.appendChild(textDiv);

        const cursor = document.createElement('span');
        cursor.className = 'streaming-cursor';
        bubble.appendChild(cursor);

        msg.appendChild(bubble);
        container.appendChild(msg);
        container.scrollTop = container.scrollHeight;

        return { msg: msg, textDiv: textDiv, cursor: cursor };
    }

    function addRetrievedDocsSection(msgElement, docs) {
        const section = document.createElement('div');
        section.className = 'retrieved-docs';

        const header = document.createElement('div');
        header.className = 'retrieved-docs-header';

        const headerLeft = document.createElement('div');
        headerLeft.className = 'retrieved-docs-header-left';
        const toggle = document.createElement('span');
        toggle.className = 'retrieved-docs-toggle';
        toggle.innerHTML = '<svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor"><path d="M7 10l5 5 5-5z"/></svg>';
        headerLeft.appendChild(toggle);
        const icon = document.createElement('span');
        icon.innerHTML = '<svg width="13" height="13" viewBox="0 0 24 24" fill="currentColor">' +
            '<path d="M14 2H6c-1.1 0-2 .9-2 2v16c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V8l-6-6zm2 16H8v-2h8v2zm0-4H8v-2h8v2zm-3-5V3.5L18.5 9H13z"/></svg>';
        headerLeft.appendChild(icon);
        const title = document.createElement('span');
        title.textContent = docs.length + ' 条参考';
        headerLeft.appendChild(title);

        const hint = document.createElement('span');
        hint.style.cssText = 'font-size:10px;color:var(--md-on-surface-variant);font-weight:400;';
        hint.textContent = '点击展开';

        header.appendChild(headerLeft);
        header.appendChild(hint);
        section.appendChild(header);

        const list = document.createElement('div');
        list.className = 'retrieved-docs-list collapsed';

        docs.forEach(function (doc) {
            const item = document.createElement('div');
            item.className = 'retrieved-doc-item';

            const itemHeader = document.createElement('div');
            itemHeader.className = 'retrieved-doc-item-header';

            const itemHeaderLeft = document.createElement('div');
            itemHeaderLeft.className = 'retrieved-doc-header-left';
            const itemToggle = document.createElement('span');
            itemToggle.className = 'retrieved-doc-toggle collapsed';
            itemToggle.innerHTML = '<svg width="12" height="12" viewBox="0 0 24 24" fill="currentColor"><path d="M7 10l5 5 5-5z"/></svg>';
            const rank = document.createElement('span');
            rank.className = 'retrieved-doc-rank';
            rank.textContent = '#' + doc.rank;
            itemHeaderLeft.appendChild(itemToggle);
            itemHeaderLeft.appendChild(rank);

            const score = document.createElement('span');
            score.className = 'retrieved-doc-score';
            score.textContent = (doc.score !== undefined ? doc.score.toFixed(6) : '-');
            itemHeader.appendChild(itemHeaderLeft);
            itemHeader.appendChild(score);

            const itemContent = document.createElement('div');
            itemContent.className = 'retrieved-doc-content collapsed';
            itemContent.textContent = doc.content;

            itemHeader.addEventListener('click', function () {
                const collapsed = itemContent.classList.toggle('collapsed');
                itemToggle.classList.toggle('collapsed', collapsed);
                if (!collapsed) {
                    itemContent.style.maxHeight = itemContent.scrollHeight + 'px';
                } else {
                    itemContent.style.maxHeight = '';
                }
            });

            item.appendChild(itemHeader);
            item.appendChild(itemContent);
            list.appendChild(item);
        });

        header.addEventListener('click', function () {
            const collapsed = list.classList.toggle('collapsed');
            toggle.classList.toggle('collapsed', collapsed);
            if (!collapsed) {
                list.style.maxHeight = list.scrollHeight + 'px';
                hint.textContent = '点击收起';
                setTimeout(function () {
                    list.style.maxHeight = 'none';
                }, 260);
            } else {
                list.style.maxHeight = list.scrollHeight + 'px';
                list.offsetHeight;
                list.style.maxHeight = '';
                hint.textContent = '点击展开';
            }
        });

        section.appendChild(list);
        msgElement.insertBefore(section, msgElement.firstChild);

        const container = document.getElementById('chatPanelMessages');
        container.scrollTop = container.scrollHeight;
    }

    function safeMarkdown(text) {
        if (!text) return '';
        if (typeof marked !== 'undefined') {
            try {
                return marked.parse(text);
            } catch (e) {
                return escapeHtml(text);
            }
        }
        return escapeHtml(text);
    }

    function updatePanelAssistantMessage(handle, text) {
        handle.textDiv.innerHTML = safeMarkdown(text);
        const container = document.getElementById('chatPanelMessages');
        container.scrollTop = container.scrollHeight;
    }

    function finalizePanelMessage(handle, text, startTime, err) {
        handle.textDiv.innerHTML = safeMarkdown(text || (err ? '[错误: ' + err.message + ']' : ''));
        if (handle.cursor && handle.cursor.parentNode) {
            handle.cursor.parentNode.removeChild(handle.cursor);
        }

        const elapsed = Date.now() - startTime;
        const meta = document.createElement('div');
        meta.className = 'chat-msg-meta';
        meta.textContent = modeLabel(chatMode) + ' · ' + elapsed + ' 毫秒';
        handle.msg.appendChild(meta);

        chatStreaming = false;
        setPanelSendButton(false);

        const container = document.getElementById('chatPanelMessages');
        container.scrollTop = container.scrollHeight;
    }

    function modeLabel(mode) {
        switch (mode) {
            case 'HYBRID': return '混合检索';
            case 'VECTOR': return '向量检索';
            case 'BM25': return 'BM25 检索';
            case 'NONE': return '直接问答';
            default: return mode;
        }
    }
})();
