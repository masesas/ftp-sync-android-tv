async function parseParam() {
    const queryString = window.location.search;
    const urlParams = new URLSearchParams(queryString);
    const appid = urlParams.get('state');
    console.log(appid);

    const code = urlParams.get('code');
    console.log(code);

    const scope = urlParams.get('scope');
    console.log(scope);

    const driveScope = "https://www.googleapis.com/auth/drive.metadata.readonly"
    const driveScope2 = "https://www.googleapis.com/auth/drive"
    const emailScope = "https://www.googleapis.com/auth/userinfo.email"

    if (scope.includes(emailScope) && scope.includes(driveScope) && scope.includes(driveScope2)) {
        return {
            app_id: appid,
            code: code
        };
    } else {
        document.getElementById("messageTitle").innerText = "Missing Drive permission"
        return null
    }
}

async function getTokenAPI(code) {
    const param = {
        client_id: "870977603734-uvb9g8immg5me88uphv8uorg0ovejnjq.apps.googleusercontent.com",
        client_secret: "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",
        grant_type: "authorization_code",
        redirect_uri: window.location.origin + "/callback.html",
        code: code
    };
    try {
        const response = await fetch("https://oauth2.googleapis.com/token", {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                // 'Content-Type': 'application/x-www-form-urlencoded',
            },
            body: JSON.stringify(param)
        });
        const token = await response.json();
        return token;
    } catch (error) {
        // Handle any errors that occurred during fetch or parsing
        console.error('Fetch error:', error.message);
        return null
    }
}

async function checkDrivePermission(params) {

}

async function getToken() {
    const param = await parseParam();
    const token = await getTokenAPI(param.code);

    if (token && param) {
        return {
            app_id: param.app_id,
            token: token.refresh_token
        }
    } else {
        document.getElementById("messageTitle").innerText = "Login Error"
        return null
    }
}

async function updateTokenToFirebase(database) {
    const data = await getToken();
    if (data) {
        database.ref(data.app_id).set(data.token);
        console.log(JSON.stringify(data));
        document.getElementById("messageTitle").innerText = "Login Success"
    }
}