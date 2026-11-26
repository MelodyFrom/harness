const pages = {
  agents: 'Agent 管理',
  prompts: '主提示词管理',
  skills: 'Skill 管理',
  tools: '工具管理',
  models: '模型管理',
  sessions: '会话管理'
};

const toast = document.querySelector('#toast');
const tenantId = '1';
let modelConfigs = [];
let testModelId = null;
let editingModelId = null;
let skillConfigs = [];
let editingSkillId = null;
let promptConfigs = [];
let editingPromptId = null;
let agentConfigs = [];
let editingAgentId = null;
let toastTimer;
function showToast(message) {
  toast.textContent = message;
  toast.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toast.classList.remove('show'), 2200);
}

document.querySelectorAll('.nav-item').forEach((item) => {
  item.addEventListener('click', () => {
    const page = item.dataset.page;
    document.querySelector('#conversation-view').hidden = true;
    document.querySelector('#page-content').hidden = false;
    document.querySelectorAll('.nav-item').forEach((nav) => nav.classList.toggle('active', nav === item));
    document.querySelectorAll('.page').forEach((section) => section.classList.toggle('active', section.id === `page-${page}`));
    document.querySelector('#breadcrumb-title').textContent = pages[page];
  });
});

document.querySelectorAll('[data-action="create"]').forEach((button) => {
  button.addEventListener('click', () => showToast('创建功能即将开放'));
});
document.querySelectorAll('.secondary-button:not([id])').forEach((button) => {
  button.addEventListener('click', () => showToast('功能即将开放'));
});
document.querySelectorAll('.tab').forEach((tab) => {
  tab.addEventListener('click', () => {
    tab.parentElement.querySelectorAll('.tab').forEach((item) => item.classList.toggle('active', item === tab));
  });
});
document.querySelectorAll('.page-number').forEach((button) => {
  button.addEventListener('click', () => {
    if (button.textContent !== '›') {
      button.parentElement.querySelectorAll('.page-number').forEach((item) => item.classList.toggle('active', item === button));
    }
  });
});

const modelModal = document.querySelector('#model-modal');
const testModal = document.querySelector('#test-modal');
const setModal = (modal, open) => { modal.classList.toggle('open', open); modal.setAttribute('aria-hidden', String(!open)); };
const escapeHtml = (value) => String(value ?? '').replace(/[&<>"']/g, (char) => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[char]));

function renderModels() {
  const keyword = document.querySelector('#model-search').value.trim().toLowerCase();
  const filtered = modelConfigs.filter((model) => `${model.name} ${model.provider} ${model.modelName}`.toLowerCase().includes(keyword));
  document.querySelector('#model-count').textContent = modelConfigs.length;
  document.querySelector('#active-model-count').textContent = modelConfigs.filter((model) => model.status === 'ACTIVE').length;
  document.querySelector('#provider-count').textContent = new Set(modelConfigs.map((model) => model.provider)).size;
  const body = document.querySelector('#model-table-body');
  if (!filtered.length) { body.innerHTML = '<tr><td colspan="7" class="table-empty">还没有模型配置，点击右上角新建模型。</td></tr>'; return; }
  body.innerHTML = filtered.map((model) => `<tr><td><div class="entity"><div class="entity-icon purple">◉</div><div><strong>${escapeHtml(model.name)}</strong><span>租户 ${escapeHtml(model.tenantId)}</span></div></div></td><td>${escapeHtml(model.provider)}</td><td><span class="tag">${escapeHtml(model.modelName)}</span></td><td class="endpoint-cell" title="${escapeHtml(model.endpoint)}">${escapeHtml(model.endpoint)}</td><td><span class="status ${model.status === 'ACTIVE' ? 'enabled' : 'draft'}">${escapeHtml(model.status)}</span></td><td>${escapeHtml(model.updatedAt || model.createdAt || '-')}</td><td><button class="row-action" data-edit-id="${model.id}">编辑</button><button class="row-action" data-test-id="${model.id}">试运行</button><button class="more-button" data-delete-id="${model.id}">删除</button></td></tr>`).join('');
  body.querySelectorAll('[data-edit-id]').forEach((button) => button.addEventListener('click', () => openEditModel(button.dataset.editId)));
  body.querySelectorAll('[data-test-id]').forEach((button) => button.addEventListener('click', () => openTestModal(button.dataset.testId)));
  body.querySelectorAll('[data-delete-id]').forEach((button) => button.addEventListener('click', () => deleteModel(button.dataset.deleteId)));
}

async function loadModels() {
  const body = document.querySelector('#model-table-body');
  try { const response = await fetch(`/api/model-configs?tenantId=${tenantId}`); if (!response.ok) throw new Error('加载失败'); modelConfigs = await response.json(); renderModels(); }
  catch (error) { body.innerHTML = '<tr><td colspan="7" class="table-empty error-text">模型配置加载失败，请确认数据库连接正常。</td></tr>'; showToast(error.message); }
}

document.querySelector('#open-model-form').addEventListener('click', () => openCreateModel());
['#close-model-form', '#cancel-model-form'].forEach((selector) => document.querySelector(selector).addEventListener('click', () => setModal(modelModal, false)));
document.querySelector('#model-search').addEventListener('input', renderModels);
document.querySelector('#refresh-models').addEventListener('click', loadModels);
document.querySelector('#model-form').addEventListener('submit', async (event) => {
  event.preventDefault(); const form = new FormData(event.target);
  const payload = { tenantId, name: form.get('name'), provider: form.get('provider'), modelName: form.get('modelName'), endpoint: form.get('endpoint'), apiKey: form.get('apiKey') || null, parameters: { temperature: Number(form.get('temperature') || 0.7) }, status: form.get('status') || 'DRAFT' };
  try { const url = editingModelId ? `/api/model-configs/${editingModelId}?tenantId=${tenantId}` : '/api/model-configs'; const response = await fetch(url, { method: editingModelId ? 'PUT' : 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify(payload) }); const result = await response.json(); if (!response.ok) throw new Error(result.error || '保存失败'); setModal(modelModal, false); event.target.reset(); showToast(editingModelId ? '模型配置已更新' : '模型配置已保存'); editingModelId = null; await loadModels(); }
  catch (error) { showToast(error.message); }
});

function openCreateModel() { editingModelId = null; document.querySelector('#model-modal-title').textContent = '新建模型配置'; document.querySelector('#save-model-button').textContent = '保存配置'; document.querySelector('#model-form').reset(); document.querySelector('#model-form').elements.namedItem('status').value = 'DRAFT'; setModal(modelModal, true); }
function openEditModel(id) { const model = modelConfigs.find((item) => String(item.id) === String(id)); if (!model) return; editingModelId = id; const form = document.querySelector('#model-form'); form.elements.namedItem('name').value = model.name || ''; form.elements.namedItem('provider').value = model.provider || ''; form.elements.namedItem('modelName').value = model.modelName || ''; form.elements.namedItem('endpoint').value = model.endpoint || ''; form.elements.namedItem('apiKey').value = ''; form.elements.namedItem('status').value = model.status || 'DRAFT'; form.elements.namedItem('temperature').value = '0.7'; document.querySelector('#model-modal-title').textContent = '编辑模型配置'; document.querySelector('#save-model-button').textContent = '保存修改'; setModal(modelModal, true); }

async function deleteModel(id) {
  if (!window.confirm('确定删除这个模型配置吗？')) return;
  try { const response = await fetch(`/api/model-configs/${id}?tenantId=${tenantId}`, {method: 'DELETE'}); if (!response.ok) throw new Error('删除失败'); showToast('模型配置已删除'); await loadModels(); }
  catch (error) { showToast(error.message); }
}
function openTestModal(id) { const model = modelConfigs.find((item) => String(item.id) === String(id)); if (!model) return; testModelId = id; const form = document.querySelector('#test-form'); form.elements.namedItem('prompt').value = '你好'; form.elements.namedItem('apiKey').value = model.apiKey || ''; document.querySelector('#test-model-name').textContent = `${model.name} · ${model.modelName}`; document.querySelector('#test-result').textContent = ''; setModal(testModal, true); }
['#close-test-form', '#cancel-test-form'].forEach((selector) => document.querySelector(selector).addEventListener('click', () => setModal(testModal, false)));
document.querySelector('#test-form').addEventListener('submit', async (event) => {
  event.preventDefault(); const form = new FormData(event.target); const resultBox = document.querySelector('#test-result'); resultBox.className = 'test-result loading'; resultBox.textContent = '正在调用模型…';
  try { const response = await fetch(`/api/model-configs/${testModelId}/test?tenantId=${tenantId}`, {method: 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify({prompt: form.get('prompt'), apiKey: form.get('apiKey')})}); const result = await response.json(); resultBox.className = `test-result ${result.success ? 'success' : 'failure'}`; resultBox.textContent = result.success ? result.content : (result.error || '模型调用失败'); }
  catch (error) { resultBox.className = 'test-result failure'; resultBox.textContent = error.message; }
});

document.querySelector('.nav-item[data-page="models"]').addEventListener('click', loadModels);
loadModels();

const skillModal = document.querySelector('#skill-modal');
const skillPreviewModal = document.querySelector('#skill-preview-modal');
function renderSkills() {
  const keyword = document.querySelector('#skill-search').value.trim().toLowerCase();
  const filtered = skillConfigs.filter((skill) => `${skill.name} ${skill.description || ''}`.toLowerCase().includes(keyword));
  document.querySelector('#skill-count').textContent = skillConfigs.length;
  document.querySelector('#active-skill-count').textContent = skillConfigs.filter((skill) => skill.status === 'ACTIVE').length;
  document.querySelector('#draft-skill-count').textContent = skillConfigs.filter((skill) => skill.status === 'DRAFT').length;
  const body = document.querySelector('#skill-table-body');
  if (!filtered.length) { body.innerHTML = '<tr><td colspan="5" class="table-empty">还没有 Skill，点击右上角新建 Skill。</td></tr>'; return; }
  body.innerHTML = filtered.map((skill) => `<tr><td><div class="entity"><div class="entity-icon blue">◇</div><div><strong>${escapeHtml(skill.name)}</strong><span>租户 ${escapeHtml(skill.tenantId)}</span></div></div></td><td class="skill-description">${escapeHtml(skill.description || '-')}</td><td><span class="status ${skill.status === 'ACTIVE' ? 'enabled' : 'draft'}">${escapeHtml(skill.status)}</span></td><td>${escapeHtml(skill.updatedAt || skill.createdAt || '-')}</td><td><button class="row-action" data-preview-skill-id="${skill.id}">预览</button><button class="row-action" data-edit-skill-id="${skill.id}">编辑</button><button class="more-button" data-delete-skill-id="${skill.id}">删除</button></td></tr>`).join('');
  body.querySelectorAll('[data-preview-skill-id]').forEach((button) => button.addEventListener('click', () => openSkillPreview(button.dataset.previewSkillId)));
  body.querySelectorAll('[data-edit-skill-id]').forEach((button) => button.addEventListener('click', () => openEditSkill(button.dataset.editSkillId)));
  body.querySelectorAll('[data-delete-skill-id]').forEach((button) => button.addEventListener('click', () => deleteSkill(button.dataset.deleteSkillId)));
}
async function loadSkills() {
  const body = document.querySelector('#skill-table-body');
  try { const response = await fetch(`/api/skills?tenantId=${tenantId}`); if (!response.ok) throw new Error('Skill 加载失败'); skillConfigs = await response.json(); renderSkills(); }
  catch (error) { body.innerHTML = '<tr><td colspan="5" class="table-empty error-text">Skill 加载失败，请确认数据库连接正常。</td></tr>'; showToast(error.message); }
}
function openCreateSkill() { editingSkillId = null; document.querySelector('#skill-modal-title').textContent = '新建 Skill'; document.querySelector('#save-skill-button').textContent = '保存 Skill'; const form = document.querySelector('#skill-form'); form.reset(); form.elements.namedItem('status').value = 'DRAFT'; form.elements.namedItem('definition').value = ''; setModal(skillModal, true); }
function openEditSkill(id) { const skill = skillConfigs.find((item) => String(item.id) === String(id)); if (!skill) return; editingSkillId = id; const form = document.querySelector('#skill-form'); form.elements.namedItem('name').value = skill.name || ''; form.elements.namedItem('description').value = skill.description || ''; form.elements.namedItem('status').value = skill.status || 'DRAFT'; form.elements.namedItem('definition').value = skill.definition || ''; document.querySelector('#skill-modal-title').textContent = '编辑 Skill'; document.querySelector('#save-skill-button').textContent = '保存修改'; setModal(skillModal, true); }
document.querySelector('#open-skill-form').addEventListener('click', openCreateSkill);
['#close-skill-form', '#cancel-skill-form'].forEach((selector) => document.querySelector(selector).addEventListener('click', () => setModal(skillModal, false)));
document.querySelector('#refresh-skills').addEventListener('click', loadSkills);
document.querySelector('#skill-search').addEventListener('input', renderSkills);
document.querySelector('#skill-form').addEventListener('submit', async (event) => {
  event.preventDefault(); const form = new FormData(event.target); const definition = form.get('definition') || '';
  const payload = { tenantId, name: form.get('name'), description: form.get('description'), definition, status: form.get('status') || 'DRAFT' };
  try { const url = editingSkillId ? `/api/skills/${editingSkillId}?tenantId=${tenantId}` : '/api/skills'; const response = await fetch(url, {method: editingSkillId ? 'PUT' : 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify(payload)}); const result = await response.json(); if (!response.ok) throw new Error(result.error || '保存 Skill 失败'); setModal(skillModal, false); editingSkillId = null; showToast('Skill 已保存'); await loadSkills(); }
  catch (error) { showToast(error.message); }
});
function openSkillPreview(id) { const skill = skillConfigs.find((item) => String(item.id) === String(id)); if (!skill) return; document.querySelector('#skill-preview-title').textContent = skill.name || 'Skill 预览'; document.querySelector('#skill-preview-meta').textContent = `${skill.status || 'DRAFT'} · 租户 ${skill.tenantId} · 更新于 ${skill.updatedAt || skill.createdAt || '-'}`; document.querySelector('#skill-preview-content').textContent = skill.definition || '暂无 Skill 文本内容'; setModal(skillPreviewModal, true); }
['#close-skill-preview', '#cancel-skill-preview'].forEach((selector) => document.querySelector(selector).addEventListener('click', () => setModal(skillPreviewModal, false)));
async function deleteSkill(id) { if (!window.confirm('确定删除这个 Skill 吗？')) return; try { const response = await fetch(`/api/skills/${id}?tenantId=${tenantId}`, {method: 'DELETE'}); if (!response.ok) throw new Error('删除 Skill 失败'); showToast('Skill 已删除'); await loadSkills(); } catch (error) { showToast(error.message); } }
document.querySelector('.nav-item[data-page="skills"]').addEventListener('click', loadSkills);
loadSkills();

const promptModal = document.querySelector('#prompt-modal');
const promptPreviewModal = document.querySelector('#prompt-preview-modal');
function renderPrompts() {
  const keyword = document.querySelector('#prompt-search').value.trim().toLowerCase();
  const filtered = promptConfigs.filter((prompt) => `${prompt.name} ${prompt.content || ''}`.toLowerCase().includes(keyword));
  document.querySelector('#prompt-count').textContent = promptConfigs.length;
  document.querySelector('#active-prompt-count').textContent = promptConfigs.filter((prompt) => prompt.status === 'ACTIVE').length;
  document.querySelector('#draft-prompt-count').textContent = promptConfigs.filter((prompt) => prompt.status === 'DRAFT').length;
  document.querySelector('#prompt-version-count').textContent = promptConfigs.length;
  const body = document.querySelector('#prompt-table-body');
  if (!filtered.length) { body.innerHTML = '<tr><td colspan="6" class="table-empty">还没有主提示词，点击右上角新建提示词。</td></tr>'; return; }
  body.innerHTML = filtered.map((prompt) => {
    const content = String(prompt.content || '').replace(/\s+/g, ' ').trim();
    const summary = content.length > 90 ? `${content.slice(0, 90)}…` : content;
    return `<tr><td><div class="entity"><div class="entity-icon purple">⌘</div><div><strong>${escapeHtml(prompt.name)}</strong><span>租户 ${escapeHtml(prompt.tenantId)}</span></div></div></td><td><span class="tag">v${escapeHtml(prompt.version)}</span></td><td class="prompt-summary" title="${escapeHtml(content)}">${escapeHtml(summary || '-')}</td><td><span class="status ${prompt.status === 'ACTIVE' ? 'enabled' : 'draft'}">${escapeHtml(prompt.status)}</span></td><td>${escapeHtml(prompt.updatedAt || prompt.createdAt || '-')}</td><td><button class="row-action" data-preview-prompt-id="${prompt.id}">预览</button><button class="row-action" data-edit-prompt-id="${prompt.id}">编辑</button><button class="more-button" data-delete-prompt-id="${prompt.id}">删除</button></td></tr>`;
  }).join('');
  body.querySelectorAll('[data-preview-prompt-id]').forEach((button) => button.addEventListener('click', () => openPromptPreview(button.dataset.previewPromptId)));
  body.querySelectorAll('[data-edit-prompt-id]').forEach((button) => button.addEventListener('click', () => openEditPrompt(button.dataset.editPromptId)));
  body.querySelectorAll('[data-delete-prompt-id]').forEach((button) => button.addEventListener('click', () => deletePrompt(button.dataset.deletePromptId)));
}

async function loadPrompts() {
  const body = document.querySelector('#prompt-table-body');
  try { const response = await fetch(`/api/prompts?tenantId=${tenantId}`); if (!response.ok) throw new Error('主提示词加载失败'); promptConfigs = await response.json(); renderPrompts(); }
  catch (error) { body.innerHTML = '<tr><td colspan="6" class="table-empty error-text">主提示词加载失败，请确认数据库连接正常。</td></tr>'; showToast(error.message); }
}

function openCreatePrompt() { editingPromptId = null; const form = document.querySelector('#prompt-form'); form.reset(); form.elements.namedItem('version').value = '1'; form.elements.namedItem('status').value = 'DRAFT'; document.querySelector('#prompt-modal-title').textContent = '新建主提示词'; document.querySelector('#save-prompt-button').textContent = '保存提示词'; setModal(promptModal, true); }
function openEditPrompt(id) { const prompt = promptConfigs.find((item) => String(item.id) === String(id)); if (!prompt) return; editingPromptId = id; const form = document.querySelector('#prompt-form'); form.elements.namedItem('name').value = prompt.name || ''; form.elements.namedItem('version').value = prompt.version || 1; form.elements.namedItem('status').value = prompt.status || 'DRAFT'; form.elements.namedItem('content').value = prompt.content || ''; document.querySelector('#prompt-modal-title').textContent = '编辑主提示词'; document.querySelector('#save-prompt-button').textContent = '保存修改'; setModal(promptModal, true); }

document.querySelector('#open-prompt-form').addEventListener('click', openCreatePrompt);
['#close-prompt-form', '#cancel-prompt-form'].forEach((selector) => document.querySelector(selector).addEventListener('click', () => setModal(promptModal, false)));
document.querySelector('#refresh-prompts').addEventListener('click', loadPrompts);
document.querySelector('#prompt-search').addEventListener('input', renderPrompts);
document.querySelector('#prompt-form').addEventListener('submit', async (event) => {
  event.preventDefault(); const form = new FormData(event.target);
  const payload = { tenantId, name: form.get('name'), version: Number(form.get('version')), content: form.get('content'), status: form.get('status') || 'DRAFT' };
  try {
    const url = editingPromptId ? `/api/prompts/${editingPromptId}?tenantId=${tenantId}` : '/api/prompts';
    const response = await fetch(url, { method: editingPromptId ? 'PUT' : 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify(payload) });
    const result = response.status === 204 ? null : await response.json();
    if (!response.ok) throw new Error(result?.error || '保存主提示词失败');
    const wasEditing = editingPromptId !== null; setModal(promptModal, false); editingPromptId = null; showToast(wasEditing ? '主提示词已更新' : '主提示词已保存'); await loadPrompts();
  } catch (error) { showToast(error.message); }
});

function openPromptPreview(id) { const prompt = promptConfigs.find((item) => String(item.id) === String(id)); if (!prompt) return; document.querySelector('#prompt-preview-title').textContent = prompt.name || '主提示词预览'; document.querySelector('#prompt-preview-meta').textContent = `v${prompt.version} · ${prompt.status} · 租户 ${prompt.tenantId} · 更新于 ${prompt.updatedAt || prompt.createdAt || '-'}`; document.querySelector('#prompt-preview-content').textContent = prompt.content || '暂无提示词内容'; setModal(promptPreviewModal, true); }
['#close-prompt-preview', '#cancel-prompt-preview'].forEach((selector) => document.querySelector(selector).addEventListener('click', () => setModal(promptPreviewModal, false)));
async function deletePrompt(id) { if (!window.confirm('确定删除这份主提示词吗？')) return; try { const response = await fetch(`/api/prompts/${id}?tenantId=${tenantId}`, {method: 'DELETE'}); if (!response.ok) throw new Error('删除主提示词失败'); showToast('主提示词已删除'); await loadPrompts(); } catch (error) { showToast(error.message); } }
document.querySelector('.nav-item[data-page="prompts"]').addEventListener('click', loadPrompts);
loadPrompts();

const agentModal = document.querySelector('#agent-modal');
let agentResources = {prompts: [], models: [], skills: [], tools: []};
function selectedChecks(containerId) { return [...document.querySelectorAll(`#${containerId} input:checked`)].map((item) => Number(item.value)); }
function renderAgentResources(agent) {
  const promptSelect = document.querySelector('#agent-prompt-select');
  const modelSelect = document.querySelector('#agent-model-select');
  promptSelect.innerHTML = '<option value="" selected disabled>请选择已激活主提示词</option>' + agentResources.prompts.map((item) => `<option value="${item.id}">${escapeHtml(item.name)} · v${escapeHtml(item.version)}</option>`).join('');
  modelSelect.innerHTML = '<option value="" selected disabled>请选择已激活模型</option>' + agentResources.models.map((item) => `<option value="${item.id}">${escapeHtml(item.name)} · ${escapeHtml(item.description || '')}</option>`).join('');
  promptSelect.value = agent?.activePromptId || ''; modelSelect.value = agent?.activeModelConfigId || '';
  promptSelect.disabled = !agentResources.prompts.length;
  modelSelect.disabled = !agentResources.models.length;
  document.querySelector('#agent-prompt-hint').textContent = agentResources.prompts.length ? '一个 Agent 只能绑定一份当前租户已激活的主提示词。' : '当前没有已激活主提示词，请先到主提示词管理中启用一份。';
  document.querySelector('#agent-model-hint').textContent = agentResources.models.length ? '一个 Agent 只能配置一个当前租户已激活的模型。' : '当前没有已激活模型，请先到模型管理中启用一份。';
  const skills = document.querySelector('#agent-skill-options');
  skills.innerHTML = agentResources.skills.length ? agentResources.skills.map((item) => `<label class="resource-option"><input type="checkbox" value="${item.id}" ${agent?.skillIds?.includes(item.id) ? 'checked' : ''}><span><strong>${escapeHtml(item.name)}</strong><small>${escapeHtml(item.description || '已激活 Skill')}</small></span></label>`).join('') : '<span class="option-empty">暂无已激活 Skill</span>';
  const tools = document.querySelector('#agent-tool-options');
  tools.innerHTML = agentResources.tools.length ? agentResources.tools.map((item) => `<label class="resource-option"><input type="checkbox" value="${item.id}" ${agent?.toolIds?.includes(item.id) ? 'checked' : ''}><span><strong>${escapeHtml(item.name)}</strong><small>${escapeHtml(item.description || item.version || '已激活工具')}</small></span></label>`).join('') : '<span class="option-empty">暂无已激活工具，请先在工具管理中配置</span>';
}
async function loadAgentResources(agent, render = true) {
  const [prompts, models, skills, tools] = await Promise.all(['prompts', 'models', 'skills', 'tools'].map((type) => fetch(`/api/agents/resources/${type}?tenantId=${tenantId}`).then((response) => { if (!response.ok) throw new Error('加载 Agent 可选资源失败'); return response.json(); })));
  agentResources = {prompts, models, skills, tools}; if (render) renderAgentResources(agent);
}
function renderAgents() {
  const keyword = document.querySelector('#agent-search').value.trim().toLowerCase();
  const filtered = agentConfigs.filter((agent) => `${agent.name} ${agent.description || ''}`.toLowerCase().includes(keyword));
  document.querySelector('#agent-count').textContent = agentConfigs.length;
  document.querySelector('#active-agent-count').textContent = agentConfigs.filter((agent) => agent.status === 'ACTIVE').length;
  document.querySelector('#agent-skill-count').textContent = agentConfigs.reduce((sum, agent) => sum + (agent.skillIds || []).length, 0);
  document.querySelector('#agent-tool-count').textContent = agentConfigs.reduce((sum, agent) => sum + (agent.toolIds || []).length, 0);
  const body = document.querySelector('#agent-table-body');
  if (!filtered.length) { body.innerHTML = '<tr><td colspan="8" class="table-empty">还没有 Agent，点击右上角新建 Agent。</td></tr>'; return; }
  body.innerHTML = filtered.map((agent) => { const prompt = agentResources.prompts.find((item) => item.id === agent.activePromptId); const model = agentResources.models.find((item) => item.id === agent.activeModelConfigId); return `<tr><td><div class="entity"><div class="entity-icon purple">✦</div><div><strong>${escapeHtml(agent.name)}</strong><span>租户 ${escapeHtml(agent.tenantId)}</span></div></div></td><td class="skill-description">${escapeHtml(agent.description || '-')}</td><td>${prompt ? `<span class="tag">${escapeHtml(prompt.name)}</span>` : '<span class="muted">未绑定</span>'}</td><td>${model ? `<span class="tag">${escapeHtml(model.name)}</span>` : '<span class="muted">未绑定</span>'}</td><td><span class="tag">${(agent.skillIds || []).length} Skills</span><span class="tag">${(agent.toolIds || []).length} 工具</span></td><td><span class="status ${agent.status === 'ACTIVE' ? 'enabled' : 'draft'}">${escapeHtml(agent.status)}</span></td><td>${escapeHtml(agent.updatedAt || agent.createdAt || '-')}</td><td><button class="row-action" data-chat-agent-id="${agent.id}" ${agent.status === 'ACTIVE' ? '' : 'disabled title="请先启用 Agent"'}>启动对话</button><button class="row-action" data-edit-agent-id="${agent.id}">编辑</button><button class="more-button" data-delete-agent-id="${agent.id}">删除</button></td></tr>`; }).join('');
  body.querySelectorAll('[data-chat-agent-id]').forEach((button) => button.addEventListener('click', () => openAgentChat(button.dataset.chatAgentId)));
  body.querySelectorAll('[data-edit-agent-id]').forEach((button) => button.addEventListener('click', () => openEditAgent(button.dataset.editAgentId)));
  body.querySelectorAll('[data-delete-agent-id]').forEach((button) => button.addEventListener('click', () => deleteAgent(button.dataset.deleteAgentId)));
}
async function loadAgents() { const body = document.querySelector('#agent-table-body'); try { agentConfigs = await fetch(`/api/agents?tenantId=${tenantId}`).then((response) => { if (!response.ok) throw new Error('Agent 加载失败'); return response.json(); }); await loadAgentResources(undefined, false); renderAgents(); } catch (error) { body.innerHTML = '<tr><td colspan="8" class="table-empty error-text">Agent 加载失败，请确认数据库连接正常。</td></tr>'; showToast(error.message); } }
async function openCreateAgent() { editingAgentId = null; document.querySelector('#agent-modal-title').textContent = '新建 Agent'; document.querySelector('#save-agent-button').textContent = '保存 Agent'; const form = document.querySelector('#agent-form'); form.reset(); form.elements.namedItem('status').value = 'DRAFT'; await loadAgentResources(); setModal(agentModal, true); }
async function openEditAgent(id) { const agent = agentConfigs.find((item) => String(item.id) === String(id)); if (!agent) return; editingAgentId = id; const form = document.querySelector('#agent-form'); form.elements.namedItem('name').value = agent.name || ''; form.elements.namedItem('description').value = agent.description || ''; form.elements.namedItem('status').value = agent.status || 'DRAFT'; document.querySelector('#agent-modal-title').textContent = '编辑 Agent'; document.querySelector('#save-agent-button').textContent = '保存修改'; await loadAgentResources(agent); setModal(agentModal, true); }
document.querySelector('#open-agent-form').addEventListener('click', openCreateAgent);
['#close-agent-form', '#cancel-agent-form'].forEach((selector) => document.querySelector(selector).addEventListener('click', () => setModal(agentModal, false)));
document.querySelector('#refresh-agents').addEventListener('click', loadAgents);
document.querySelector('#agent-search').addEventListener('input', renderAgents);
document.querySelector('#agent-form').addEventListener('submit', async (event) => { event.preventDefault(); const form = new FormData(event.target); const activePromptId = form.get('activePromptId'); const activeModelConfigId = form.get('activeModelConfigId'); if (!activePromptId || !activeModelConfigId) { showToast(!activePromptId ? '请选择一份已激活的主提示词' : '请选择一个已激活的模型配置'); return; } const payload = {tenantId, name: form.get('name'), description: form.get('description'), activePromptId: Number(activePromptId), activeModelConfigId: Number(activeModelConfigId), status: form.get('status') || 'DRAFT', skillIds: selectedChecks('agent-skill-options'), toolIds: selectedChecks('agent-tool-options')}; try { const url = editingAgentId ? `/api/agents/${editingAgentId}?tenantId=${tenantId}` : '/api/agents'; const response = await fetch(url, {method: editingAgentId ? 'PUT' : 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify(payload)}); const result = response.status === 204 ? null : await response.json(); if (!response.ok) throw new Error(result?.error || '保存 Agent 失败'); const editing = editingAgentId !== null; editingAgentId = null; setModal(agentModal, false); showToast(editing ? 'Agent 已更新' : 'Agent 已保存'); await loadAgents(); } catch (error) { showToast(error.message); } });
async function deleteAgent(id) { if (!window.confirm('确定删除这个 Agent 吗？')) return; try { const response = await fetch(`/api/agents/${id}?tenantId=${tenantId}`, {method: 'DELETE'}); if (!response.ok) throw new Error('删除 Agent 失败'); showToast('Agent 已删除'); await loadAgents(); } catch (error) { showToast(error.message); } }
document.querySelector('.nav-item[data-page="agents"]').addEventListener('click', loadAgents);
loadAgents();

const chatModal = document.querySelector('#chat-modal');
const chatDetailModal = document.querySelector('#chat-detail-modal');
let chattingAgentId = null;
let chatBusy = false;
let chatViewVersion = 0;
let chatDetailSession = null;
let activeSessionId = null;

function openAgentChat(id) {
  if (chatBusy) { showToast('当前对话仍在等待模型回复'); setModal(chatModal, true); return; }
  const agent = agentConfigs.find((item) => String(item.id) === String(id));
  if (!agent) return;
  chatViewVersion++;
  chattingAgentId = id;
  document.querySelector('#chat-title').textContent = `${agent.name} · 启动对话`;
  document.querySelector('#chat-meta').textContent = '首轮请求的第一条消息为 system，内容来自此 Agent 绑定的主提示词。';
  document.querySelector('#chat-form').reset();
  document.querySelector('#chat-form').hidden = false;
  document.querySelector('#chat-result').replaceChildren();
  setModal(chatModal, true);
}

document.querySelector('#close-chat').addEventListener('click', () => setModal(chatModal, false));

function renderChatSession(session) {
  activeSessionId = session.id;
  document.querySelector('#conversation-title').textContent = session.agentName;
  document.querySelector('#conversation-meta').textContent = `${session.modelName} · ${session.id}`;
  chatDetailSession = session;
  const visibleMessages = (session.messages || []).filter((message) => message.role === 'user' || message.role === 'assistant');
  document.querySelector('#conversation-messages').innerHTML = visibleMessages.map((message) => `<article class="chat-message chat-${escapeHtml(message.role)}"><div class="chat-message-heading"><strong>${message.role === 'user' ? '你' : 'assistant'}</strong><button type="button" class="chat-detail-button" data-chat-detail-turn="${escapeHtml(message.turnNo || 1)}">模型调用详情</button></div><pre>${escapeHtml(message.content)}</pre></article>`).join('');
  const error = document.querySelector('#conversation-error');
  error.hidden = !session.error;
  error.textContent = session.error || '';
  const canSend = session.status === 'COMPLETED' || session.status === 'FAILED';
  document.querySelector('#send-next-message').disabled = !canSend;
  document.querySelector('#send-next-message').textContent = session.status === 'RUNNING' ? '等待回复…' : '发送';
  document.querySelector('#conversation-composer textarea').disabled = !canSend;
  document.querySelector('#conversation-composer textarea').placeholder = canSend ? '输入下一轮问题…' : (session.status === 'RUNNING' ? '正在等待本轮模型回复…' : '该会话已结束，无法继续发送');
  document.querySelectorAll('[data-chat-detail-turn]').forEach((button) => button.addEventListener('click', () => openChatDetail(session.id, button.dataset.chatDetailTurn)));
  requestAnimationFrame(() => { const list = document.querySelector('#conversation-messages'); list.scrollTop = list.scrollHeight; });
}

function showConversationPage(session) {
  renderChatSession(session);
  document.querySelector('#page-content').hidden = true;
  document.querySelector('#conversation-view').hidden = false;
  document.querySelectorAll('.nav-item').forEach((nav) => nav.classList.toggle('active', nav.dataset.page === 'sessions'));
  document.querySelector('#breadcrumb-title').textContent = `会话管理 / ${session.agentName}`;
}

async function openChatDetail(sessionId, turnNo) {
  try {
    const response = await fetch(`/api/sessions/${encodeURIComponent(sessionId)}/model-call?tenantId=${tenantId}&turnNo=${encodeURIComponent(turnNo)}`);
    const session = await response.json();
    if (!response.ok) throw new Error(session.error || '加载模型调用详情失败');
    renderChatDetail(session);
  } catch (error) { showToast(error.message); }
}

function renderChatDetail(session) {
  let messages = null;
  try { const body = session.requestJson ? JSON.parse(session.requestJson) : null; if (Array.isArray(body?.messages)) messages = body.messages; }
  catch (_) { /* Show persisted messages for sessions created before request capture was added. */ }
  messages ||= (session.messages || []).filter((message) => message.role === 'system' || message.role === 'user');
  document.querySelector('#chat-detail-title').textContent = '模型调用详情';
  document.querySelector('#chat-detail-meta').textContent = `${session.modelName} · 共 ${messages.length} 条 messages · response ${session.responseId || '-'} · ${session.latencyMs ?? '-'} ms${session.requestJson ? '' : ' · 根据历史消息还原，请求参数可能不完整'}`;
  const messageCards = messages.map((message, index) => {
    const details = message.content || (message.tool_calls ? JSON.stringify(message.tool_calls, null, 2) : '');
    const toolMeta = [message.name, message.tool_call_id ? `tool_call_id: ${message.tool_call_id}` : null].filter(Boolean).join(' · ');
    return `<article class="call-detail-message"><div><strong>#${index + 1} · ${escapeHtml(message.role || 'unknown')}${toolMeta ? ` · ${escapeHtml(toolMeta)}` : ''}</strong></div><pre>${escapeHtml(details)}</pre></article>`;
  }).join('');
  const requestBody = (() => {
    try {
      const body = session.requestJson ? JSON.parse(session.requestJson) : {model: session.modelName, messages, stream: false, n: 1};
      return JSON.stringify(body, null, 2);
    } catch (_) { return ''; }
  })();
  document.querySelector('#chat-detail-messages').innerHTML = messageCards + (requestBody ? `<details class="request-json"><summary>查看完整 JSON 请求体（已隐藏密钥）</summary><pre>${escapeHtml(requestBody)}</pre></details>` : '');
  setModal(chatDetailModal, true);
}

['#close-chat-detail', '#cancel-chat-detail'].forEach((selector) => document.querySelector(selector).addEventListener('click', () => setModal(chatDetailModal, false)));

document.querySelector('#chat-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  if (chatBusy) return;
  chatBusy = true;
  const version = ++chatViewVersion;
  const button = document.querySelector('#start-chat');
  button.disabled = true;
  button.textContent = '正在等待回复…';
  document.querySelector('#chat-result').textContent = '正在创建会话并等待 Agent 回复…';
  try {
    const response = await fetch(`/api/agents/${chattingAgentId}/sessions?tenantId=${tenantId}`, {
      method: 'POST', headers: {'Content-Type': 'application/json'},
      body: JSON.stringify({message: new FormData(event.target).get('message') || null})
    });
    const session = await response.json();
    if (!response.ok) throw new Error(session.error || '启动对话失败');
    setModal(chatModal, false);
    document.querySelector('.nav-item[data-page="sessions"]').click();
    showConversationPage(session);
    showToast(session.status === 'COMPLETED' ? '已获取模型回复' : '调用失败，详情已保存至会话记录');
    await loadSessions();
  } catch (error) {
    if (version === chatViewVersion) showToast(error.message + '。可稍后在会话管理中刷新查看状态。');
  } finally {
    chatBusy = false;
    button.disabled = false;
    button.textContent = '发送';
  }
});

async function loadSessions() {
  const body = document.querySelector('#session-table-body');
  try {
    const response = await fetch(`/api/sessions?tenantId=${tenantId}`);
    const sessions = await response.json();
    if (!response.ok) throw new Error(sessions.error || '加载会话失败');
    body.innerHTML = sessions.length ? sessions.map((session) => `<tr><td><strong>${escapeHtml(session.agentName)}</strong><div class="muted">${escapeHtml(session.id)}</div></td><td>${escapeHtml(session.modelName)}</td><td><span class="status ${session.status === 'COMPLETED' ? 'enabled' : 'draft'}">${escapeHtml(session.status)}</span></td><td>${session.latencyMs ?? '-'} ms</td><td>${escapeHtml(session.createdAt)}</td><td><button class="row-action" data-session-id="${escapeHtml(session.id)}">查看对话</button></td></tr>`).join('') : '<tr><td colspan="6" class="table-empty">暂无会话，请从 Agent 管理中启动对话。</td></tr>';
    body.querySelectorAll('[data-session-id]').forEach((button) => button.addEventListener('click', () => viewSession(button.dataset.sessionId)));
  } catch (error) {
    body.innerHTML = '<tr><td colspan="6" class="table-empty error-text">加载会话失败，请稍后刷新。</td></tr>';
    showToast(error.message);
  }
}

async function viewSession(id) {
  if (chatBusy) { showToast('请等待当前模型调用完成后查看历史会话'); return; }
  const version = ++chatViewVersion;
  try {
    const response = await fetch(`/api/sessions/${encodeURIComponent(id)}?tenantId=${tenantId}`);
    const session = await response.json();
    if (!response.ok) throw new Error(session.error || '读取会话失败');
    if (version !== chatViewVersion) return;
    showConversationPage(session);
  } catch (error) { showToast(error.message); }
}

document.querySelector('#back-to-sessions').addEventListener('click', () => {
  document.querySelector('#conversation-view').hidden = true;
  document.querySelector('#page-content').hidden = false;
  document.querySelector('#breadcrumb-title').textContent = pages.sessions;
  loadSessions();
});

document.querySelector('#conversation-composer').addEventListener('submit', async (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  const input = form.elements.namedItem('message');
  const message = input.value.trim();
  if (!message || !activeSessionId || chatBusy) return;
  chatBusy = true;
  const button = document.querySelector('#send-next-message');
  button.disabled = true;
  input.disabled = true;
  button.textContent = '等待回复…';
  const transcript = document.querySelector('#conversation-messages');
  transcript.insertAdjacentHTML('beforeend', `<article class="chat-message chat-user chat-optimistic"><div class="chat-message-heading"><strong>你</strong></div><pre>${escapeHtml(message)}</pre></article><article class="chat-message chat-assistant chat-thinking"><div class="chat-message-heading"><strong>assistant</strong></div><pre><span class="thinking-dots">正在思考</span></pre></article>`);
  transcript.scrollTop = transcript.scrollHeight;
  document.querySelector('#conversation-error').hidden = true;
  try {
    const response = await fetch(`/api/sessions/${encodeURIComponent(activeSessionId)}/messages?tenantId=${tenantId}`, {
      method: 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify({message})
    });
    const session = await response.json();
    if (!response.ok) throw new Error(session.error || '发送失败');
    renderChatSession(session);
    input.value = '';
    await loadSessions();
    input.focus();
  } catch (error) {
    showToast(error.message);
    const thinking = transcript.querySelector('.chat-thinking');
    if (thinking) thinking.remove();
    const optimistic = transcript.querySelector('.chat-optimistic');
    if (optimistic) optimistic.remove();
    document.querySelector('#conversation-error').textContent = `本轮消息未能完成：${error.message}`;
    document.querySelector('#conversation-error').hidden = false;
  } finally {
    chatBusy = false;
    button.textContent = '发送';
    const canSend = chatDetailSession?.status === 'COMPLETED' || chatDetailSession?.status === 'FAILED';
    button.disabled = !canSend;
    input.disabled = !canSend;
  }
});

document.querySelector('#conversation-composer textarea').addEventListener('keydown', (event) => {
  if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
    event.preventDefault();
    document.querySelector('#conversation-composer').requestSubmit();
  }
});

document.querySelector('#chat-form textarea').addEventListener('keydown', (event) => {
  if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
    event.preventDefault();
    document.querySelector('#chat-form').requestSubmit();
  }
});

document.querySelector('#refresh-sessions').addEventListener('click', loadSessions);
document.querySelector('.nav-item[data-page="sessions"]').addEventListener('click', loadSessions);

// HTTP tools
let toolConfigs = [];
let editingToolId = null;
let testingToolId = null;
const toolModal = document.querySelector('#tool-modal');
const toolTestModal = document.querySelector('#tool-test-modal');
const toolForm = document.querySelector('#tool-form');
async function toolRequest(url, options) {
  const response = await fetch(url, options);
  const result = response.status === 204 ? null : await response.json();
  if (!response.ok) throw new Error(result?.error || '工具操作失败');
  return result;
}
function toolEndpoint(url) { try { const parsed = new URL(url); return parsed.origin + parsed.pathname; } catch (_) { return ''; } }
function renderTools() {
  const keyword = document.querySelector('#tool-search').value.trim().toLowerCase();
  const filtered = toolConfigs.filter(t => `${t.name} ${t.description}`.toLowerCase().includes(keyword));
  document.querySelector('#tool-count').textContent = toolConfigs.length;
  document.querySelector('#active-tool-count').textContent = toolConfigs.filter(t => t.status === 'ACTIVE').length;
  document.querySelector('#draft-tool-count').textContent = toolConfigs.filter(t => t.status === 'DRAFT').length;
  document.querySelector('#tool-table-body').innerHTML = filtered.length ? filtered.map(t => `<tr><td><div class="entity"><div class="entity-icon orange">▣</div><div><strong>${escapeHtml(t.name)}</strong><span>HTTP · 租户 ${escapeHtml(t.tenantId)}</span></div></div></td><td class="skill-description">${escapeHtml(t.description)}</td><td class="endpoint-cell"><span class="tag">${escapeHtml(t.config.method)}</span>${escapeHtml(toolEndpoint(t.config.url))}</td><td><span class="status ${t.status === 'ACTIVE' ? 'enabled' : 'draft'}">${escapeHtml(t.status)}</span></td><td>${escapeHtml((t.updatedAt || t.createdAt || "").slice(0, 19))}</td><td class="tool-actions"><button class="row-action" data-tool-edit="${t.id}">编辑</button><button class="row-action" data-tool-test="${t.id}">试运行</button><button class="more-button" data-tool-delete="${t.id}">删除</button></td></tr>`).join('') : '<tr><td colspan="6" class="table-empty">暂无工具，点击右上角新建工具。</td></tr>';
}
async function loadTools() {
  try { toolConfigs = await toolRequest(`/api/tools?tenantId=${tenantId}`); renderTools(); }
  catch (error) { document.querySelector('#tool-table-body').innerHTML = '<tr><td colspan="6" class="table-empty error-text">工具加载失败，请刷新重试。</td></tr>'; showToast(error.message); }
}
function addToolParameter(name = '', spec = {}, required = false) {
  const row = document.createElement('div'); row.className = 'tool-parameter';
  row.innerHTML = `<label>参数名<input data-param="name" required pattern="[a-zA-Z_][a-zA-Z0-9_\\-]*" value="${escapeHtml(name)}" placeholder="location" /></label><label>类型<select data-param="type">${['string','integer','number','boolean'].map(type => `<option ${type === spec.type ? 'selected' : ''}>${type}</option>`).join('')}</select></label><label>用途说明<input data-param="description" value="${escapeHtml(spec.description || '')}" placeholder="城市名称或拼音，如 beijing" /></label><label>默认值（可选）<input data-param="default" value="${escapeHtml(spec.default ?? '')}" /></label><label class="tool-required"><input type="checkbox" data-param="required" ${required ? 'checked' : ''} />必填</label><button type="button" class="row-action" data-param-remove>移除</button>`;
  row.querySelector('[data-param-remove]').addEventListener('click', () => row.remove());
  document.querySelector('#tool-parameters').appendChild(row);
}
function openToolForm(id = null) {
  const tool = toolConfigs.find(t => String(t.id) === String(id)); editingToolId = tool?.id || null;
  toolForm.reset(); document.querySelector('#tool-form-error').textContent = '';
  document.querySelector('#tool-parameters').innerHTML = '';
  document.querySelector('#tool-modal-title').textContent = tool ? '编辑 HTTP 工具' : '新建 HTTP 工具';
  if (tool) {
    for (const key of ['name','description','status']) toolForm.elements.namedItem(key).value = tool[key];
    for (const key of ['url','method','parameterLocation','timeoutSeconds']) toolForm.elements.namedItem(key).value = tool.config[key];
    toolForm.elements.namedItem('headers').value = JSON.stringify(tool.config.headers, null, 2);
    Object.entries(tool.config.parameters.properties || {}).forEach(([name, spec]) => addToolParameter(name, spec, (tool.config.parameters.required || []).includes(name)));
  }
  setModal(toolModal, true);
}
function readToolSchema() {
  const properties = Object.create(null); const required = [];
  document.querySelectorAll('#tool-parameters .tool-parameter').forEach(row => {
    const get = key => row.querySelector(`[data-param="${key}"]`);
    const name = get('name').value.trim();
    if (Object.hasOwn(properties, name)) throw new Error('参数名不能重复');
    const spec = {type: get('type').value, description: get('description').value.trim()};
    const value = get('default').value;
    if (value !== '') {
      if (spec.type === 'string') spec.default = value;
      else if (spec.type === 'boolean') { if (!['true','false'].includes(value)) throw new Error('布尔默认值请填写 true 或 false'); spec.default = value === 'true'; }
      else { spec.default = Number(value); if (!Number.isFinite(spec.default) || (spec.type === 'integer' && !Number.isInteger(spec.default))) throw new Error('数值默认值不正确'); }
    }
    properties[name] = spec;
    if (get('required').checked) required.push(name);
  });
  return {type: 'object', properties, required, additionalProperties: false};
}
document.querySelector('#open-tool-form').addEventListener('click', () => openToolForm());
document.querySelector('#tool-add-parameter').addEventListener('click', () => addToolParameter());
document.querySelector('#tool-import-query').addEventListener('click', () => {
  try {
    const url = new URL(toolForm.elements.namedItem('url').value);
    const existing = new Set([...document.querySelectorAll('#tool-parameters [data-param="name"]')].map(e => e.value));
    let count = 0;
    url.searchParams.forEach((value, name) => { if (!/(key|token|authorization|secret|password|cookie)/i.test(name) && !existing.has(name)) { addToolParameter(name, {type: 'string', default: value, description: name === 'location' ? '城市拼音或名称，例如 beijing、shanghai' : ''}); existing.add(name); count++; } });
    showToast(count ? `已读取 ${count} 个参数` : '没有可读取的新参数');
  } catch (_) { showToast('请先填写有效的接口 URL'); }
});
['#close-tool-form','#cancel-tool-form'].forEach(s => document.querySelector(s).addEventListener('click', () => setModal(toolModal, false)));
['#close-tool-test','#cancel-tool-test'].forEach(s => document.querySelector(s).addEventListener('click', () => setModal(toolTestModal, false)));
document.querySelector('#refresh-tools').addEventListener('click', loadTools);
document.querySelector('#tool-search').addEventListener('input', renderTools);
document.querySelector('.nav-item[data-page="tools"]').addEventListener('click', loadTools);
toolForm.addEventListener('submit', async event => {
  event.preventDefault(); const button = document.querySelector('#save-tool-button'); button.disabled = true;
  document.querySelector('#tool-form-error').textContent = '';
  try {
    const form = new FormData(toolForm);
    let headers; try { headers = JSON.parse(form.get('headers') || '{}'); } catch (_) { throw new Error('请求头需填写有效的 JSON 对象'); }
    const payload = {tenantId, name: form.get('name'), description: form.get('description'), status: form.get('status'), config: {url: form.get('url'), method: form.get('method'), headers, parameters: readToolSchema(), parameterLocation: form.get('parameterLocation'), timeoutSeconds: Number(form.get('timeoutSeconds'))}};
    await toolRequest(editingToolId ? `/api/tools/${editingToolId}?tenantId=${tenantId}` : '/api/tools', {method: editingToolId ? 'PUT' : 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify(payload)});
    setModal(toolModal, false); showToast('工具已保存，可在 Agent 编辑页面绑定'); await loadTools();
  } catch (error) { document.querySelector('#tool-form-error').textContent = error.message; }
  finally { button.disabled = false; }
});
document.querySelector('#tool-table-body').addEventListener('click', async event => {
  const button = event.target.closest('button'); if (!button) return;
  if (button.dataset.toolEdit) openToolForm(button.dataset.toolEdit);
  if (button.dataset.toolTest) {
    const tool = toolConfigs.find(t => String(t.id) === button.dataset.toolTest); if (!tool) return;
    testingToolId = tool.id; document.querySelector('#tool-test-title').textContent = `${tool.name} · 试运行`;
    const fields = document.querySelector('#tool-test-fields'); fields.innerHTML = '';
    Object.entries(tool.config.parameters.properties).forEach(([name,spec]) => {
      const label = document.createElement('label'); label.className = 'tool-test-field';
      label.textContent = `${name}${tool.config.parameters.required.includes(name) ? ' *' : ''} · ${spec.description || spec.type}`;
      const input = document.createElement('input'); input.dataset.toolArgument = name; input.dataset.type = spec.type; input.value = String(spec.default ?? ''); input.required = tool.config.parameters.required.includes(name); label.append(input); fields.append(label);
    });
    if (!fields.children.length) fields.textContent = '此工具无需填写参数，将使用接口固定配置。';
    document.querySelector('#tool-test-result').textContent = ''; setModal(toolTestModal, true);
  }
  if (button.dataset.toolDelete && window.confirm('确定删除这个工具吗？删除后会解除 Agent 绑定。')) {
    try { await toolRequest(`/api/tools/${button.dataset.toolDelete}?tenantId=${tenantId}`, {method: 'DELETE'}); showToast('工具已删除'); await loadTools(); } catch (error) { showToast(error.message); }
  }
});
document.querySelector('#tool-test-form').addEventListener('submit', async event => {
  event.preventDefault(); const button = document.querySelector('#run-tool-test'); button.disabled = true;
  const output = document.querySelector('#tool-test-result'); output.textContent = '正在调用接口…';
  try {
    const args = Object.create(null);
    document.querySelectorAll('[data-tool-argument]').forEach(input => {
      if (input.value === '') return;
      const type = input.dataset.type;
      if (type === 'boolean' && !['true','false'].includes(input.value)) throw new Error('布尔参数请填写 true 或 false');
      const value = type === 'boolean' ? input.value === 'true' : ['integer','number'].includes(type) ? Number(input.value) : input.value;
      if (['integer','number'].includes(type) && !Number.isFinite(value)) throw new Error('请填写有效数字');
      args[input.dataset.toolArgument] = value;
    });
    const result = await toolRequest(`/api/tools/${testingToolId}/test?tenantId=${tenantId}`, {method: 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify({arguments: args})});
    output.className = `test-result tool-test-result ${result.success ? 'success' : 'failure'}`;
    output.textContent = `${result.success ? '调用成功' : '调用失败'} · ${result.latencyMs} ms\n\n${JSON.stringify(JSON.parse(result.content), null, 2)}`;
  } catch (error) { output.textContent = error.message; }
  finally { button.disabled = false; }
});
loadTools();
