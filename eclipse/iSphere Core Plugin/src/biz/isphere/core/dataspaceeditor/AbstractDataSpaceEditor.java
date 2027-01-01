/*******************************************************************************
 * Copyright (c) 2012-2016 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspaceeditor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.commands.ExecutionException;
import org.eclipse.core.commands.IHandler;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.jface.action.Action;
import org.eclipse.jface.action.IStatusLineManager;
import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.text.IFindReplaceTarget;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.ui.IEditorInput;
import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.IEditorSite;
import org.eclipse.ui.PartInitException;
import org.eclipse.ui.handlers.IHandlerService;
import org.eclipse.ui.part.EditorPart;

import biz.isphere.core.ISpherePlugin;
import biz.isphere.core.Messages;
import biz.isphere.core.dataspace.DecimalDataAreaValue;
import biz.isphere.core.dataspace.DesignerBytes;
import biz.isphere.core.dataspace.IDataSpace;
import biz.isphere.core.dataspace.file.DataSpaceExportHandler;
import biz.isphere.core.dataspace.rse.AbstractWrappedDataSpace;
import biz.isphere.core.dataspace.rse.SelectDataSpaceEditor;
import biz.isphere.core.dataspaceeditor.delegates.AbstractDataSpaceEditorDelegate;
import biz.isphere.core.dataspaceeditor.delegates.CharacterDataAreaEditorDelegate;
import biz.isphere.core.dataspaceeditor.delegates.DataSpaceEditorDelegate;
import biz.isphere.core.dataspaceeditor.delegates.DecimalDataAreaEditorDelegate;
import biz.isphere.core.dataspaceeditor.delegates.HexDataSpaceEditorDelegate;
import biz.isphere.core.dataspaceeditor.delegates.LogicalDataAreaEditorDelegate;
import biz.isphere.core.dataspaceeditor.delegates.UnsupportedDataAreaEditorDelegate;
import biz.isphere.core.dataspaceeditordesigner.model.DEditor;
import biz.isphere.core.dataspaceeditordesigner.repository.DataSpaceEditorRepository;
import biz.isphere.core.internal.IEditor;
import biz.isphere.core.internal.ISeries;
import biz.isphere.core.internal.ObjectLock;
import biz.isphere.core.internal.ObjectLockManager;
import biz.isphere.core.internal.RemoteObject;
import biz.isphere.core.objecteditor.AbstractObjectEditorInput;

public abstract class AbstractDataSpaceEditor extends EditorPart implements IFindReplaceTarget {

    public static final int VALUE_LABEL_WIDTH_HINT = 40;
    public static final int SPACER_WIDTH_HINT = 10;

    private boolean isDirty;
    private IDataSpace wrappedDataArea;
    private AbstractDataSpaceEditorDelegate editorDelegate;
    private DataSpaceEditorRepository repository;
    private ObjectLockManager objectLockManager;
    private ObjectLock objectLock;
    private String mode;
    private StatusLine statusLine;

    public AbstractDataSpaceEditor() {
        isDirty = false;
        objectLockManager = new ObjectLockManager(0);
    }

    public void setStatusLine(StatusLine statusLine) {
        this.statusLine = statusLine;
    }

    public StatusLine getStatusLine() {
        return statusLine;
    }

    protected IStatusLineManager getStatusLineManager() {
        IStatusLineManager manager = getEditorSite().getActionBars().getStatusLineManager();
        return manager;
    }

    @Override
    public void createPartControl(Composite aParent) {

        Composite editorParent = new Composite(aParent, SWT.NONE);
        GridLayout editorParentLayout = new GridLayout(1, false);
        editorParentLayout.marginTop = 5;
        editorParentLayout.marginWidth = 10;
        editorParent.setLayout(editorParentLayout);

        Composite header = new Composite(editorParent, SWT.NONE);
        header.setLayout(new GridLayout(3, false));

        String type = "";
        String length = "0"; //$NON-NLS-1$
        String text = "";
        if (isDataSpaceLoaded()) {
            type = getWrappedDataArea().getDataType();
            length = getWrappedDataArea().getLengthAsText();
            text = getWrappedDataArea().getText();
        }

        createHeadline(header, Messages.Type_colon, type);
        createHeadline(header, Messages.Length_colon, length);
        createHeadline(header, Messages.Text_colon, text);

        editorDelegate = createEditorDelegate();
        if (isDataSpaceLoaded()) {
            editorDelegate.createPartControl(editorParent);
        }

        registerDelegateActions();

        if (!isContentEditable()) {
            editorDelegate.setEnabled(false);
            String message = getNotEditableMessage();
            if (message != null) {
                editorDelegate.setStatusMessage(message);
            }
        }

    }

    /**
     * Returns whether the editor has loaded the content of the data space.
     *
     * @return <code>true</code>, if the content is loaded
     */
    protected boolean isDataSpaceLoaded() {
        return wrappedDataArea != null;
    }

    /**
     * Returns whether the content can be changed. The editor of an object of
     * the IBM i can change it in mode EDIT, when it could lock the object.
     *
     * @return <code>true</code>, if the content can be changed
     */
    protected boolean isContentEditable() {
        return IEditor.EDIT.equals(mode) && objectLock != null;
    }

    /**
     * Returns the message, that tells the user, why the content cannot be
     * changed, or <code>null</code>.
     *
     * @return message or <code>null</code>
     */
    protected String getNotEditableMessage() {
        if (IEditor.EDIT.equals(mode) && objectLock == null) {
            return getObjectLockMessage(null);
        }
        return null;
    }

    private void createHeadline(Composite aHeader, String aLabel, String aValue) {
        Label lblText = new Label(aHeader, SWT.NONE);
        GridData lblTextLayoutData = new GridData();
        lblText.setLayoutData(lblTextLayoutData);
        lblText.setText(aLabel);

        Composite spacer = new Composite(aHeader, SWT.NONE);
        GridData spacerLayoutData = new GridData();
        spacerLayoutData.widthHint = SPACER_WIDTH_HINT;
        spacerLayoutData.heightHint = 1;
        spacer.setLayoutData(spacerLayoutData);

        Label dataAreaText = new Label(aHeader, SWT.NONE);
        GridData headlineLayoutData = new GridData();
        dataAreaText.setLayoutData(headlineLayoutData);
        dataAreaText.setText(aValue);
    }

    @Override
    public void firePropertyChange(int propertyId) {
        super.firePropertyChange(propertyId);
    }

    /**
     * Lets the delegate save the content. When the content cannot be changed
     * (see {@link #isContentEditable()}), nothing is saved and the monitor is
     * canceled.
     *
     * @param aMonitor - progress monitor
     */
    @Override
    public void doSave(IProgressMonitor aMonitor) {

        if (!isContentEditable()) {
            aMonitor.setCanceled(true);
            return;
        }

        editorDelegate.doSave(aMonitor);
    }

    @Override
    public void doSaveAs() {
        // not supported
    }

    /**
     * Lets the delegate write the values of its fields into the content of the
     * editor. For an editor of a PC file, the content is in memory, so that
     * nothing is saved anywhere else. The delegate resets the dirty flag of the
     * editor.
     *
     * @param monitor - progress monitor, canceled by the delegate on errors
     * @return <code>true</code>, if the values were taken
     */
    protected boolean applyFieldsToDataSpace(IProgressMonitor monitor) {
        editorDelegate.doSave(monitor);
        return !monitor.isCanceled();
    }

    @Override
    public void init(IEditorSite aSite, IEditorInput anInput) throws PartInitException {
        setSite(aSite);
        setInput(anInput);
        setPartName(anInput.getName());

        wrappedDataArea = initDataSpace(anInput);

        repository = DataSpaceEditorRepository.getInstance();
    }

    /**
     * Loads the content of the editor. The editors of objects of the IBM i lock
     * the object in mode EDIT and return <code>null</code>, if the object
     * cannot be locked.
     *
     * @param anInput - the editor input
     * @return the content or <code>null</code>
     * @throws PartInitException
     */
    protected IDataSpace initDataSpace(IEditorInput anInput) throws PartInitException {

        setTitleImage(((AbstractObjectEditorInput)anInput).getTitleImage());

        AbstractObjectEditorInput input = (AbstractObjectEditorInput)anInput;

        mode = input.getMode();

        try {

            if (mode.equals(IEditor.EDIT)) {
                objectLock = objectLockManager.setExclusiveAllowReadLock(input.getRemoteObject());
                if (objectLock == null) {
                    MessageDialog.openError(getSite().getShell(), Messages.E_R_R_O_R, getObjectLockMessage(Messages.Data_cannot_be_changed));
                }
            }

            if ((mode.equals(IEditor.EDIT) && objectLock != null) || mode.equals(IEditor.DISPLAY)) {
                return createDataSpaceWrapper(input.getRemoteObject());
            } else {
                return null;
            }

        } catch (Exception e) {
            throw new PartInitException(e.getMessage(), e);
        }
    }

    /**
     * Creates the content of an object of the IBM i. Editors, that do not work
     * on objects of the IBM i, override {@link #initDataSpace(IEditorInput)}
     * instead.
     *
     * @param remoteObject - object of the IBM i
     * @return content of the object
     * @throws Exception
     */
    protected AbstractWrappedDataSpace createDataSpaceWrapper(RemoteObject remoteObject) throws Exception {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean isDirty() {
        return isDirty;
    }

    @Override
    public boolean isSaveAsAllowed() {
        return false;
    }

    @Override
    public void setFocus() {
        editorDelegate.setInitialFocus();
    }

    public IDataSpace getWrappedDataArea() {
        return wrappedDataArea;
    }

    public void setDirty(boolean anIsDirty) {
        isDirty = anIsDirty;
        firePropertyChange(IEditorPart.PROP_DIRTY);
    }

    private String getObjectLockMessage(String secondLeveltext) {
        String message = objectLockManager.getErrorMessage();
        if (message == null) {
            return ""; //$NON-NLS-1$
        }

        if (secondLeveltext == null) {
            return message;
        }

        return message + "\n\n" + secondLeveltext;
    }

    /**
     * Returns the layouts of the Data Space Editor Designer for a data area or
     * user space. A layout repository, that cannot be read, must not keep the
     * editor from opening: the error is logged and the editor opens without a
     * layout.
     * 
     * @param remoteObject - data area or user space
     * @return layouts of the object or <code>null</code>, if they cannot be
     *         read
     */
    private DEditor[] getDataSpaceEditorsForObject(RemoteObject remoteObject) {

        try {
            return repository.getDataSpaceEditorsForObject(remoteObject);
        } catch (Exception e) {
            ISpherePlugin.logError("*** Could not load the layouts of the Data Space Editor Designer ***", e); //$NON-NLS-1$
        } catch (LinkageError e) {
            ISpherePlugin.logError("*** Could not load the layouts of the Data Space Editor Designer ***", e); //$NON-NLS-1$
        }

        return null;
    }

    /**
     * Creates the editor delegate depending on the type of the data area.
     * <p>
     * If the data area is of an unsupported type, a special
     * {@link UnsupportedDataAreaEditorDelegate} is returned. A character data
     * area, whose text a text field cannot keep or whose text has not one
     * character per byte, is shown in the hex editor (see
     * {@link CharacterDataAreaText}). So is a character data area with bytes,
     * that its CCSID does not define (see {@link CharacterDataAreaConverter}).
     * A decimal data area, whose value the editor selected from the Data Space
     * Editor Designer cannot show, because the value has more digits than the
     * data area (see {@link DesignerBytes#fitsDecimal(BigDecimal, int, int)}),
     * is shown in the default editor of decimal data areas. This is only a
     * safeguard: the zoned bytes of the editor have room for every value of the
     * data area, also for a negative value, that needs all digits.
     *
     * @return editor delegate
     */
    private AbstractDataSpaceEditorDelegate createEditorDelegate() {

        if (getWrappedDataArea() == null) {
            return new UnsupportedDataAreaEditorDelegate(this);
        }

        DEditor selectedEditor = null;
        DEditor[] dEditors = null;
        if (getWrappedDataArea().getRemoteObject() != null) {
            dEditors = getDataSpaceEditorsForObject(getWrappedDataArea().getRemoteObject());
        }
        if (dEditors != null) {
            if (dEditors.length >= 1) {
                SelectDataSpaceEditor dialogSelector = new SelectDataSpaceEditor(getSite().getShell(), dEditors);
                if (dialogSelector.open() == Dialog.OK) {
                    selectedEditor = dialogSelector.getSelectedDialog();
                }
            }
        }

        if (selectedEditor != null) {
            if (AbstractWrappedDataSpace.DECIMAL.equals(getWrappedDataArea().getDataType())) {
                BigDecimal value = getWrappedDataArea().getDecimalValue();
                if (!DesignerBytes.fitsDecimal(value, getWrappedDataArea().getLength(), getWrappedDataArea().getDecimalPositions())) {
                    DecimalDataAreaEditorDelegate decimalEditorDelegate = new DecimalDataAreaEditorDelegate(this);
                    decimalEditorDelegate.setHintMessage(Messages.bind(Messages.DataSpaceEditor_Value_A_does_not_fit_into_layout_B,
                        DecimalDataAreaValue.toText(value), selectedEditor.getName()));
                    return decimalEditorDelegate;
                }
            }
            return new DataSpaceEditorDelegate(this, selectedEditor);
        }

        if (ISeries.USRSPC.equals(getWrappedDataArea().getObjectType())) {
            return new HexDataSpaceEditorDelegate(this);
        } else if (AbstractWrappedDataSpace.CHARACTER.equals(getWrappedDataArea().getDataType())) {
            String text = getWrappedDataArea().getStringValue();
            if (CharacterDataAreaText.needsHexEditor(text, getWrappedDataArea().getLength())) {
                HexDataSpaceEditorDelegate hexEditorDelegate = new HexDataSpaceEditorDelegate(this);
                if (CharacterDataAreaText.needsHexEditor(text)) {
                    hexEditorDelegate.setHintMessage(Messages.DataSpaceEditor_Content_shown_in_hex_editor);
                } else {
                    hexEditorDelegate.setHintMessage(Messages.DataSpaceEditor_Multi_byte_content_shown_in_hex_editor);
                }
                return hexEditorDelegate;
            }
            String undefinedBytesHint = getUndefinedBytesHint(text);
            if (undefinedBytesHint != null) {
                HexDataSpaceEditorDelegate hexEditorDelegate = new HexDataSpaceEditorDelegate(this);
                hexEditorDelegate.setHintMessage(undefinedBytesHint);
                return hexEditorDelegate;
            }
            return new CharacterDataAreaEditorDelegate(this);
        } else if (AbstractWrappedDataSpace.DECIMAL.equals(getWrappedDataArea().getDataType())) {
            return new DecimalDataAreaEditorDelegate(this);
        } else if (AbstractWrappedDataSpace.LOGICAL.equals(getWrappedDataArea().getDataType())) {
            return new LogicalDataAreaEditorDelegate(this);
        }

        return new UnsupportedDataAreaEditorDelegate(this);
    }

    /**
     * Returns the hint for the hex editor, if the text of a character data area
     * does not give its bytes again, because they contain bytes, that the CCSID
     * does not define. A text field would save them as substitution characters.
     *
     * @param text - text of the character data area or <code>null</code>
     * @return hint or <code>null</code>, if the text gives the same bytes or if
     *         the bytes cannot be checked
     */
    private String getUndefinedBytesHint(String text) {

        if (text == null) {
            return null;
        }

        try {
            CharacterDataAreaConverter converter = getWrappedDataArea().getCharacterDataAreaConverter();
            byte[] bytes = getWrappedDataArea().getBytes();
            if (converter.isRoundTripExact(text, bytes)) {
                return null;
            }
            return Messages.bind(Messages.DataSpaceEditor_Undefined_bytes_shown_in_hex_editor_A, Integer.toString(converter.getCcsid()));
        } catch (Throwable e) {
            ISpherePlugin.logError("Failed to check the bytes of the character data area.", e); //$NON-NLS-1$
            return null;
        }
    }

    /**
     * Registers the actions, the delegate wants to override.
     * <p>
     * Some delegates, such as the {@link CharacterDataAreaEditorDelegate}, may
     * want to change the behavior of the <i>Find & Replace</i>, <i>Copy</i>,
     * <i>Cut</i> and <i>Paste</i> actions to match their specific needs.
     */
    public void registerDelegateActions() {

        final Action findReplaceAction = editorDelegate.getFindReplaceAction(this);
        if (findReplaceAction != null) {
            IHandlerService handlerService = getEditorSite().getService(IHandlerService.class);
            IHandler handler = new AbstractHandler() {
                public Object execute(ExecutionEvent event) throws ExecutionException {
                    findReplaceAction.run();
                    return null;
                }
            };
            handlerService.activateHandler("org.eclipse.ui.edit.findReplace", handler); //$NON-NLS-1$
        }
    }

    /**
     * Overridden, to dispose resources allocated by the delegate.
     */
    @Override
    public void dispose() {
        if (editorDelegate != null) {
            editorDelegate.dispose();
        }
        objectLockManager.dispose();
        super.dispose();
    }

    public void doGoTo() {
        editorDelegate.doGoTo();
    }

    /**
     * Returns whether the content can be exported to a PC file.
     *
     * @return <code>true</code>, if the content is loaded
     */
    public boolean canExport() {
        return isDataSpaceLoaded();
    }

    /**
     * Exports the object of the editor to a PC file: the content stored on the
     * IBM i, not the unsaved changes of the editor.
     */
    public void doExport() {

        if (!canExport()) {
            return;
        }

        if (isDirty() && !MessageDialog.openConfirm(getSite().getShell(), Messages.DataSpaceFile_Export_to_PC_File,
            Messages.DataSpaceFile_Editor_has_unsaved_changes)) {
            return;
        }

        AbstractObjectEditorInput input = (AbstractObjectEditorInput)getEditorInput();
        List<RemoteObject> objects = new ArrayList<RemoteObject>();
        objects.add(input.getRemoteObject());
        DataSpaceExportHandler.exportObjects(getSite().getShell(), input.getConnection(), objects);
    }

    public boolean canGoTo() {
        return editorDelegate.canGoTo();
    }

    /**
     * Lets the delegate cut the selection, only when the content can be changed
     * (see {@link #isContentEditable()}).
     */
    public void doCut() {
        if (isContentEditable()) {
            editorDelegate.doCut();
        }
    }

    /**
     * Returns whether the selection can be cut: only when the content can be
     * changed (see {@link #isContentEditable()}).
     *
     * @return <code>true</code>, if the selection can be cut
     */
    public boolean canCut() {
        return isContentEditable() && editorDelegate.canCut();
    }

    public void doCopy() {
        editorDelegate.doCopy();
    }

    public boolean canCopy() {
        return editorDelegate.canCopy();
    }

    /**
     * Lets the delegate paste the clipboard, only when the content can be
     * changed (see {@link #isContentEditable()}).
     */
    public void doPaste() {
        if (isContentEditable()) {
            editorDelegate.doPaste();
        }
    }

    /**
     * Returns whether the clipboard can be pasted: only when the content can be
     * changed (see {@link #isContentEditable()}). Otherwise the clipboard is
     * not checked.
     *
     * @return <code>true</code>, if the clipboard can be pasted
     */
    public boolean canPaste() {
        return isContentEditable() && editorDelegate.canPaste();
    }

    /**
     * Lets the delegate delete the selection, only when the content can be
     * changed (see {@link #isContentEditable()}).
     */
    public void doDelete() {
        if (isContentEditable()) {
            editorDelegate.doDelete();
        }
    }

    /**
     * Returns whether the selection can be deleted: only when the content can
     * be changed (see {@link #isContentEditable()}).
     *
     * @return <code>true</code>, if the selection can be deleted
     */
    public boolean canDelete() {
        return isContentEditable() && editorDelegate.canDelete();
    }

    public void doSelectAll() {
        editorDelegate.doSelectAll();
    }

    public boolean canSelectAll() {
        return editorDelegate.canSelectAll();
    }

    public void doRedo() {
        editorDelegate.doRedo();
    }

    public boolean canRedo() {
        return editorDelegate.canRedo();
    }

    public void doUndo() {
        editorDelegate.doUndo();
    }

    public boolean canUndo() {
        return editorDelegate.canUndo();
    }

    public void updateActionsStatusAndStatusLine() {

        // The status line first: updateActionStatus() may rebuild the status
        // line (IActionBars.updateActionBars()), which creates only the fields
        // that the delegate of this editor shows.
        editorDelegate.updateStatusLine();
        editorDelegate.updateActionStatus();
    }

    /**
     * Returns whether a find operation can be performed.
     * 
     * @return whether a find operation can be performed
     * @see IFindReplaceTarget
     */
    public boolean canPerformFind() {
        return editorDelegate.canPerformFind();
    }

    /**
     * Searches for a string starting at the given widget offset and using the
     * specified search directives. If a string has been found it is selected
     * and its start offset is returned.
     * 
     * @param aWidgetOffset - the widget offset at which searching starts
     * @param aFindString - the string which should be found
     * @param aSearchForward - <code>true</code> searches forward,
     *        <code>false</code> backwards
     * @param aCaseSensitive - <code>true</code> performs a case sensitive
     *        search, <code>false</code> an insensitive search
     * @param aWholeWord - if <code>true</code> only occurrences are reported in
     *        which the findString stands as a word by itself
     * @return the position of the specified string, or -1 if the string has not
     *         been found
     * @see IFindReplaceTarget
     */
    public int findAndSelect(int aWidgetOffset, String aFindString, boolean aSearchForward, boolean aCaseSensitive, boolean aWholeWord) {
        return editorDelegate.findAndSelect(aWidgetOffset, aFindString, aSearchForward, aCaseSensitive, aWholeWord);
    }

    /**
     * Returns the currently selected range of characters as a offset and length
     * in widget coordinates.
     * 
     * @return the currently selected character range in widget coordinates
     * @see IFindReplaceTarget
     */
    public Point getSelection() {
        return editorDelegate.getSelection();
    }

    /**
     * Returns the currently selected characters as a string.
     * 
     * @return the currently selected characters
     * @see IFindReplaceTarget
     */
    public String getSelectionText() {
        return editorDelegate.getSelectionText();
    }

    /**
     * Returns whether this target can be modified: only when the content can be
     * changed (see {@link #isContentEditable()}).
     *
     * @return <code>true</code> if target can be modified
     * @see IFindReplaceTarget
     */
    public boolean isEditable() {
        return isContentEditable() && editorDelegate.isEditable();
    }

    /**
     * Replaces the currently selected range of characters with the given text.
     * This target must be editable. Otherwise nothing happens, also when the
     * content cannot be changed (see {@link #isContentEditable()}).
     *
     * @param aText - the substitution text
     * @see IFindReplaceTarget
     */
    public void replaceSelection(String aText) {
        if (isContentEditable()) {
            editorDelegate.replaceSelection(aText);
        }
    }
}
