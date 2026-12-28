// Chat and travel-plan page logic, with the Account and Knowledge views. The token lives only in this variable
// (page memory, Q2 A): a reload clears it, sign-out clears it, and a token refusal clears it.
// Messages and account details are rendered with textContent, never as HTML. The page has no
// inline scripts (Content Security Policy). The Account view is a view of this page: the address
// stays /chat (BR1.31).
(function () {
  'use strict';

  var token = null;
  var conversationId = null;

  var signInPage = document.getElementById('sign-in-page');
  var chatPage = document.getElementById('chat-page');
  var accountPage = document.getElementById('account-page');
  var signInForm = document.getElementById('sign-in-form');
  var signInMessage = document.getElementById('sign-in-message');
  var chatForm = document.getElementById('chat-form');
  var chatInput = document.getElementById('chat-input');
  var chatMessages = document.getElementById('chat-messages');
  var signOutButton = document.getElementById('sign-out-button');
  var accountButton = document.getElementById('account-button');
  var accountBackButton = document.getElementById('account-back-button');
  var accountSignOutButton = document.getElementById('account-sign-out-button');
  var accountProfile = document.getElementById('account-profile');
  var passwordForm = document.getElementById('password-form');
  var currentPasswordInput = document.getElementById('current-password');
  var newPasswordInput = document.getElementById('new-password');
  var confirmPasswordInput = document.getElementById('confirm-password');
  var passwordMessage = document.getElementById('password-message');
  var createAccountSection = document.getElementById('create-account-section');
  var createAccountForm = document.getElementById('create-account-form');
  var createAccountMessage = document.getElementById('create-account-message');

  // Plain-words names for the fields the server names in a refusal.
  var FIELD_LABELS = {
    username: 'username',
    email: 'email address',
    initialPassword: 'initial password',
    role: 'role',
    currentPassword: 'current password',
    newPassword: 'new password',
    file: 'file',
    title: 'title',
    author: 'author',
    sourceType: 'source type',
    query: 'query',
    topK: 'number of matches',
    limit: 'page size',
    cursor: 'page'
  };

  function showSignIn(message) {
    token = null;
    conversationId = null;
    chatPage.hidden = true;
    accountPage.hidden = true;
    knowledgePage.hidden = true;
    knowledgeButton.hidden = true;
    signInPage.hidden = false;
    signInMessage.textContent = message || '';
    accountProfile.textContent = '';
    passwordMessage.textContent = '';
    createAccountMessage.textContent = '';
    currentPasswordInput.value = '';
    newPasswordInput.value = '';
    confirmPasswordInput.value = '';
    if (window.location.pathname !== '/') {
      history.replaceState(null, '', '/');
    }
  }

  function showChat() {
    signInPage.hidden = true;
    accountPage.hidden = true;
    knowledgePage.hidden = true;
    chatPage.hidden = false;
    signInMessage.textContent = '';
    chatInput.focus();
    if (window.location.pathname !== '/chat') {
      history.pushState(null, '', '/chat');
    }
  }

  function showAccount() {
    signInPage.hidden = true;
    chatPage.hidden = true;
    knowledgePage.hidden = true;
    accountPage.hidden = false;
    passwordMessage.textContent = '';
    createAccountMessage.textContent = '';
    loadProfile();
  }

  function send(method, path, body, bearer) {
    var headers = {};
    if (bearer) {
      headers['Authorization'] = 'Bearer ' + bearer;
    }
    if (body !== undefined) {
      headers['Content-Type'] = 'application/json';
    }
    return fetch(path, {
      method: method,
      headers: headers,
      body: body === undefined ? undefined : JSON.stringify(body)
    });
  }

  function problemOf(response) {
    return response.json().catch(function () { return {}; });
  }

  function appendMessage(kind, text) {
    var item = document.createElement('div');
    item.className = 'message message-' + kind;
    item.textContent = text;
    chatMessages.appendChild(item);
    item.scrollIntoView({ block: 'end' });
  }

  // A 401 for a missing, invalid, or revoked token ends the session. A wrong current password is
  // also a 401, but it is the caller's to fix, so it stays on the Account view.
  function endsSession(response, problem) {
    return response.status === 401 && problem.code !== 'CREDENTIALS_INVALID';
  }

  // The plain-words message for a refusal: the server's own detail, or a field-named line for a
  // validation failure.
  function refusalText(problem, fallback) {
    if (problem.code === 'VALIDATION_FAILED') {
      var field = FIELD_LABELS[problem.field] || 'form';
      return 'Check the ' + field + ' and try again.';
    }
    return problem.detail || fallback;
  }

  function reportRefusal(target, response, problem, fallback) {
    if (endsSession(response, problem)) {
      showSignIn('Please sign in again.');
      return;
    }
    target.textContent = refusalText(problem, fallback);
  }

  function roleLabel(role) {
    return role === 'ADMINISTRATOR' ? 'Administrator' : 'Traveller';
  }

  function showProfile(profile) {
    accountProfile.textContent =
      'Signed in as ' + profile.username + ' (' + roleLabel(profile.role) + ').';
    createAccountSection.hidden = profile.role !== 'ADMINISTRATOR';
  }

  function loadProfile() {
    accountProfile.textContent = 'Loading your account.';
    send('GET', '/api/v1/account', undefined, token)
      .then(function (response) {
        if (!response.ok) {
          return problemOf(response).then(function (problem) {
            reportRefusal(accountProfile, response, problem, 'Your account could not be loaded. Try again.');
          });
        }
        return response.json().then(showProfile);
      })
      .catch(function () {
        accountProfile.textContent = 'Your account could not be loaded. Check your connection and try again.';
      });
  }

  function signOut() {
    var bearer = token;
    send('POST', '/api/v1/logout', undefined, bearer)
      .catch(function () { /* the token is dropped locally either way */ })
      .then(function () {
        chatMessages.textContent = '';
        showSignIn('You have signed out.');
      });
  }

  signInForm.addEventListener('submit', function (event) {
    event.preventDefault();
    signInMessage.textContent = '';
    var body = {
      username: signInForm.elements.username.value,
      password: signInForm.elements.password.value
    };
    signInForm.elements.password.value = '';
    send('POST', '/api/v1/login', body)
      .then(function (response) {
        if (response.ok) {
          return response.json().then(function (issued) {
            token = issued.token;
            showChat();
            refreshRole();
          });
        }
        return response.json().catch(function () { return {}; }).then(function (problem) {
          signInMessage.textContent = problem.code === 'CREDENTIALS_INVALID'
            ? 'The username or password is incorrect.'
            : 'Sign-in failed. Try again shortly.';
        });
      })
      .catch(function () {
        signInMessage.textContent = 'Sign-in failed. Check your connection and try again.';
      });
  });

  chatForm.addEventListener('submit', function (event) {
    event.preventDefault();
    var text = chatInput.value.trim();
    if (!text) {
      return;
    }
    chatInput.value = '';
    appendMessage('user', text);
    send('POST', '/api/v1/chat/messages', { conversationId: conversationId, message: text }, token)
      .then(function (response) {
        if (response.status === 401) {
          showSignIn('Please sign in again.');
          return null;
        }
        if (!response.ok) {
          throw new Error('chat request failed');
        }
        return response.json();
      })
      .then(function (reply) {
        if (reply) {
          conversationId = reply.conversationId;
          appendMessage('assistant', reply.reply);
        }
      })
      .catch(function () {
        appendMessage('error', 'The message was not sent. Try again.');
      });
  });

  accountButton.addEventListener('click', showAccount);
  accountBackButton.addEventListener('click', showChat);
  signOutButton.addEventListener('click', signOut);
  accountSignOutButton.addEventListener('click', signOut);

  passwordForm.addEventListener('submit', function (event) {
    event.preventDefault();
    passwordMessage.textContent = '';
    if (newPasswordInput.value !== confirmPasswordInput.value) {
      passwordMessage.textContent = 'The new passwords do not match.';
      return;
    }
    var body = {
      currentPassword: currentPasswordInput.value,
      newPassword: newPasswordInput.value
    };
    send('PUT', '/api/v1/account/password', body, token)
      .then(function (response) {
        if (response.status === 204) {
          currentPasswordInput.value = '';
          newPasswordInput.value = '';
          confirmPasswordInput.value = '';
          passwordMessage.textContent = 'Password saved.';
          return null;
        }
        return problemOf(response).then(function (problem) {
          reportRefusal(passwordMessage, response, problem, 'The password could not be saved. Try again.');
        });
      })
      .catch(function () {
        passwordMessage.textContent = 'The password could not be saved. Check your connection and try again.';
      });
  });

  createAccountForm.addEventListener('submit', function (event) {
    event.preventDefault();
    createAccountMessage.textContent = '';
    var fields = createAccountForm.elements;
    var body = {
      username: fields.username.value,
      email: fields.email.value,
      initialPassword: fields.initialPassword.value,
      role: fields.role.value
    };
    send('POST', '/api/v1/admin/users', body, token)
      .then(function (response) {
        if (response.status === 201) {
          return response.json().then(function (created) {
            createAccountForm.reset();
            createAccountMessage.textContent = 'Account created for ' + created.username + '.';
          });
        }
        return problemOf(response).then(function (problem) {
          if (problem.code === 'DUPLICATE') {
            createAccountMessage.textContent = problem.field === 'email'
              ? 'That email address is already in use.'
              : 'That username is already in use.';
            return;
          }
          reportRefusal(createAccountMessage, response, problem, 'The account could not be created. Try again.');
        });
      })
      .catch(function () {
        createAccountMessage.textContent = 'The account could not be created. Check your connection and try again.';
      });
  });

  // ---- Knowledge base view (Screen 4, BR4.1). An Administrator-only view of /chat. ----
  var knowledgeButton = document.getElementById('knowledge-button');
  var knowledgePage = document.getElementById('knowledge-page');
  var knowledgeBackButton = document.getElementById('knowledge-back-button');
  var knowledgeSignOutButton = document.getElementById('knowledge-sign-out-button');
  var loadForm = document.getElementById('load-form');
  var loadMessage = document.getElementById('load-message');
  var documentList = document.getElementById('document-list');
  var documentsMoreButton = document.getElementById('documents-more-button');
  var replaceSection = document.getElementById('replace-section');
  var replaceTarget = document.getElementById('replace-target');
  var replaceForm = document.getElementById('replace-form');
  var replaceMessage = document.getElementById('replace-message');
  var replaceCancelButton = document.getElementById('replace-cancel-button');
  var testForm = document.getElementById('test-form');
  var testTopK = document.getElementById('test-top-k');
  var testResults = document.getElementById('test-results');
  var testMessage = document.getElementById('test-message');
  var deleteDialog = document.getElementById('delete-dialog');
  var deletePrompt = document.getElementById('delete-prompt');
  var deleteConfirmButton = document.getElementById('delete-confirm-button');
  var deleteCancelButton = document.getElementById('delete-cancel-button');
  var nextCursor = null;
  var replaceTargetId = null;
  var pendingDeleteId = null;

  // The Knowledge base button is shown only to an Administrator (BR4.1); the server checks again.
  function refreshRole() {
    send('GET', '/api/v1/account', undefined, token)
      .then(function (response) {
        return response.ok ? response.json() : null;
      })
      .then(function (profile) {
        knowledgeButton.hidden = !(profile && profile.role === 'ADMINISTRATOR');
      })
      .catch(function () {
        knowledgeButton.hidden = true;
      });
  }

  function showKnowledge() {
    signInPage.hidden = true;
    chatPage.hidden = true;
    accountPage.hidden = true;
    knowledgePage.hidden = false;
    loadMessage.textContent = '';
    testMessage.textContent = '';
    testResults.textContent = '';
    closeReplace();
    loadDocuments(true);
  }

  function actionButton(label, testId, onClick) {
    var button = document.createElement('button');
    button.type = 'button';
    button.textContent = label;
    button.setAttribute('data-testid', testId);
    button.addEventListener('click', onClick);
    return button;
  }

  function documentItem(doc) {
    var item = document.createElement('li');
    item.setAttribute('data-testid', 'document-item');
    var title = document.createElement('strong');
    title.textContent = doc.title;
    var details = document.createElement('span');
    details.textContent = [doc.author, doc.sourceType, 'loaded ' + doc.loadedAt].filter(Boolean).join(' | ');
    item.appendChild(title);
    item.appendChild(details);
    item.appendChild(actionButton('Replace', 'document-replace-button', function () { openReplace(doc); }));
    item.appendChild(actionButton('Delete', 'document-delete-button', function () { askDelete(doc); }));
    return item;
  }

  // The first page replaces the list; "Show more" appends the next page with its cursor (BR4.14).
  function loadDocuments(reset) {
    var path = '/api/v1/kb/documents?limit=20';
    if (!reset && nextCursor) {
      path += '&cursor=' + encodeURIComponent(nextCursor);
    }
    if (reset) {
      documentList.textContent = '';
      nextCursor = null;
    }
    send('GET', path, undefined, token)
      .then(function (response) {
        if (!response.ok) {
          return problemOf(response).then(function (problem) {
            reportRefusal(loadMessage, response, problem, 'The documents could not be listed. Try again.');
          });
        }
        return response.json().then(function (page) {
          page.items.forEach(function (doc) {
            documentList.appendChild(documentItem(doc));
          });
          if (reset && page.items.length === 0) {
            var empty = document.createElement('li');
            empty.textContent = 'No documents are loaded yet.';
            documentList.appendChild(empty);
          }
          nextCursor = page.nextCursor;
          documentsMoreButton.hidden = !nextCursor;
        });
      })
      .catch(function () {
        loadMessage.textContent = 'The documents could not be listed. Check your connection and try again.';
      });
  }

  function closeReplace() {
    replaceTargetId = null;
    replaceSection.hidden = true;
    replaceForm.reset();
    replaceMessage.textContent = '';
  }

  function openReplace(doc) {
    replaceTargetId = doc.documentId;
    replaceTarget.textContent = 'Replacing ' + doc.title + '. The document keeps its id; its text is swapped.';
    replaceMessage.textContent = '';
    replaceForm.elements.title.value = doc.title;
    replaceForm.elements.author.value = doc.author || '';
    replaceSection.hidden = false;
  }

  function askDelete(doc) {
    pendingDeleteId = doc.documentId;
    deletePrompt.textContent = 'Delete ' + doc.title + '? It will no longer be searched, and this cannot be undone.';
    deleteDialog.showModal();
  }

  loadForm.addEventListener('submit', function (event) {
    event.preventDefault();
    loadMessage.textContent = '';
    fetch('/api/v1/kb/load', {
      method: 'POST',
      headers: { 'Authorization': 'Bearer ' + token },
      body: new FormData(loadForm)
    })
      .then(function (response) {
        if (response.status === 201) {
          return response.json().then(function (created) {
            loadForm.reset();
            loadMessage.textContent = 'Loaded ' + created.title + '.';
            loadDocuments(true);
          });
        }
        return problemOf(response).then(function (problem) {
          reportRefusal(loadMessage, response, problem, 'The document could not be loaded. Try again.');
        });
      })
      .catch(function () {
        loadMessage.textContent = 'The document could not be loaded. Check your connection and try again.';
      });
  });

  replaceForm.addEventListener('submit', function (event) {
    event.preventDefault();
    if (!replaceTargetId) {
      return;
    }
    replaceMessage.textContent = '';
    fetch('/api/v1/kb/documents/' + encodeURIComponent(replaceTargetId), {
      method: 'PUT',
      headers: { 'Authorization': 'Bearer ' + token },
      body: new FormData(replaceForm)
    })
      .then(function (response) {
        if (response.ok) {
          return response.json().then(function (replaced) {
            closeReplace();
            loadMessage.textContent = 'Replaced ' + replaced.title + '.';
            loadDocuments(true);
          });
        }
        return problemOf(response).then(function (problem) {
          if (problem.code === 'NOT_FOUND') {
            replaceMessage.textContent = 'That document no longer exists. Refresh the list.';
            return;
          }
          reportRefusal(replaceMessage, response, problem, 'The document could not be replaced. Try again.');
        });
      })
      .catch(function () {
        replaceMessage.textContent = 'The document could not be replaced. Check your connection and try again.';
      });
  });

  replaceCancelButton.addEventListener('click', closeReplace);

  deleteCancelButton.addEventListener('click', function () {
    pendingDeleteId = null;
    deleteDialog.close();
  });

  deleteConfirmButton.addEventListener('click', function () {
    var id = pendingDeleteId;
    pendingDeleteId = null;
    deleteDialog.close();
    if (!id) {
      return;
    }
    send('DELETE', '/api/v1/kb/documents/' + encodeURIComponent(id), undefined, token)
      .then(function (response) {
        if (response.status === 204) {
          loadMessage.textContent = 'Document deleted.';
          loadDocuments(true);
          return null;
        }
        return problemOf(response).then(function (problem) {
          reportRefusal(loadMessage, response, problem, 'The document could not be deleted. Try again.');
        });
      })
      .catch(function () {
        loadMessage.textContent = 'The document could not be deleted. Check your connection and try again.';
      });
  });

  testForm.addEventListener('submit', function (event) {
    event.preventDefault();
    testMessage.textContent = '';
    testResults.textContent = '';
    var body = { query: testForm.elements.query.value, topK: Number(testTopK.value) };
    send('POST', '/api/v1/kb/retrieve', body, token)
      .then(function (response) {
        if (!response.ok) {
          return problemOf(response).then(function (problem) {
            reportRefusal(testMessage, response, problem, 'The test could not be run. Try again.');
          });
        }
        return response.json().then(function (result) {
          if (result.matches.length === 0) {
            testMessage.textContent = 'No matching knowledge was found.';
            return;
          }
          result.matches.forEach(function (match) {
            var item = document.createElement('li');
            item.setAttribute('data-testid', 'test-result-item');
            item.textContent = match.title + ' (score ' + match.score.toFixed(2) + '): ' + match.excerpt;
            testResults.appendChild(item);
          });
        });
      })
      .catch(function () {
        testMessage.textContent = 'The test could not be run. Check your connection and try again.';
      });
  });

  knowledgeButton.addEventListener('click', showKnowledge);
  knowledgeBackButton.addEventListener('click', showChat);
  knowledgeSignOutButton.addEventListener('click', signOut);
  documentsMoreButton.addEventListener('click', function () {
    loadDocuments(false);
  });

  showSignIn('');
})();
